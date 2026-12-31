package ar.encomunidad.acuerdos.postgres;

import static java.util.stream.Collectors.groupingBy;

import ar.encomunidad.acuerdos.Acuerdo;
import ar.encomunidad.acuerdos.Acuerdos;
import ar.encomunidad.acuerdos.Conformidad;
import ar.encomunidad.acuerdos.Conformidad.Firma;
import ar.encomunidad.acuerdos.Constancia;
import ar.encomunidad.acuerdos.Contacto;
import ar.encomunidad.acuerdos.Parte;
import ar.encomunidad.acuerdos.VersionAcuerdo;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Con SQL: un acuerdo se lee y se guarda siempre entero, y son pocas tablas. */
@Repository
class AcuerdosEnPostgres implements Acuerdos {

    private static final String DE_UNA_INSTITUCION = "select acuerdo from acuerdo_parte where institucion = ?";
    private static final String UNO = "select cast(? as uuid)";

    private final JdbcClient base;

    AcuerdosEnPostgres(JdbcClient base) {
        this.base = base;
    }

    private record De<T>(UUID acuerdo, T valor) {
    }

    /** Todas las consultas ven el mismo momento: si no, podrían mezclar un acuerdo a medio cambiar. */
    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Acuerdo> de(UUID institucion) {
        return leer(DE_UNA_INSTITUCION, institucion);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<Acuerdo> porId(UUID id) {
        return leer(UNO, id).stream().findFirst();
    }

    /** Primero bloquea y después lee: así ve lo que hizo quien lo tenía antes. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Acuerdo> paraCambiar(UUID id) {
        base.sql("select id from acuerdo where id = ? for update").param(id).query(UUID.class).optional();
        return leer(UNO, id).stream().findFirst();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void agregar(Acuerdo a) {
        base.sql("insert into acuerdo (id, creado) values (?, ?)").params(a.id(), hora(a.versiones().getFirst().creada())).update();
        for (int i = 0; i < a.partes().size(); i++) {
            Parte p = a.partes().get(i);
            Contacto contacto = p.contacto().orElseThrow();
            base.sql("insert into acuerdo_parte (acuerdo, lugar, institucion, cargo, via) values (?, ?, ?, ?, ?)")
                    .params(a.id(), i + 1, p.institucion(), contacto.cargo(), contacto.via()).update();
        }
        guardarLoDemas(a);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void actualizar(Acuerdo a) {
        base.sql("update acuerdo set baja = ?, borrado = ? where id = ?")
                .params(a.baja().map(AcuerdosEnPostgres::hora).orElse(null), a.borrado(), a.id()).update();
        for (Parte p : a.partes()) {
            base.sql("update acuerdo_parte set cargo = ?, via = ?, borrado = ? where acuerdo = ? and institucion = ?")
                    .params(p.contacto().map(Contacto::cargo).orElse(null), p.contacto().map(Contacto::via).orElse(null),
                            p.contacto().isEmpty(), a.id(), p.institucion()).update();
        }
        guardarLoDemas(a);
    }

    private void guardarLoDemas(Acuerdo a) {
        for (Constancia c : a.constancias()) {
            base.sql("""
                    insert into acuerdo_constancia (id, acuerdo, cargo, medio, fecha, borrado) values (?, ?, ?, ?, ?, ?)
                    on conflict (id) do update set cargo = excluded.cargo, borrado = excluded.borrado""")
                    .params(c.id(), a.id(), c.cargo().orElse(null), c.medio().name(), c.fecha(), c.cargo().isEmpty()).update();
        }
        // Por número: la que se reemplaza va antes que la que pasa a valer, y nunca hay dos vigentes.
        for (VersionAcuerdo v : a.versiones()) {
            base.sql("""
                    insert into acuerdo_version (acuerdo, numero, proposito, vencimiento, estado, creada_por, creada, borrado)
                    values (?, ?, ?, ?, ?, ?, ?, ?)
                    on conflict (acuerdo, numero) do update
                        set proposito = excluded.proposito, estado = excluded.estado, borrado = excluded.borrado""")
                    .params(a.id(), v.numero(), v.proposito().orElse(null), v.vencimiento().orElse(null), v.estado().name(),
                            v.creadaPor(), hora(v.creada()), v.proposito().isEmpty()).update();
            for (Conformidad c : v.conformidades()) {
                base.sql("""
                        insert into acuerdo_conformidad (acuerdo, version, institucion, constancia, registrada_por, registrada,
                            ratificada_por, ratificada)
                        values (?, ?, ?, ?, ?, ?, ?, ?)
                        on conflict (acuerdo, version, institucion) do update
                            set ratificada_por = excluded.ratificada_por, ratificada = excluded.ratificada""")
                        .params(a.id(), v.numero(), c.institucion(), c.constancia().orElse(null), c.registrada().usuario(),
                                hora(c.registrada().cuando()), c.ratificacion().map(Firma::usuario).orElse(null),
                                c.ratificacion().map(Firma::cuando).map(AcuerdosEnPostgres::hora).orElse(null)).update();
            }
        }
    }

    /** @param cuales subconsulta con un parámetro. Siempre una de las constantes de esta clase */
    private List<Acuerdo> leer(String cuales, UUID parametro) {
        Map<UUID, List<De<Parte>>> partes = base.sql("select * from acuerdo_parte where acuerdo in (" + cuales + ") order by lugar")
                .param(parametro)
                .query((f, n) -> new De<>(f.getObject("acuerdo", UUID.class), new Parte(f.getObject("institucion", UUID.class),
                        f.getBoolean("borrado") ? Optional.empty() : Optional.of(new Contacto(f.getString("cargo"), f.getString("via"))))))
                .list().stream().collect(groupingBy(De::acuerdo));
        Map<UUID, List<De<Constancia>>> constancias = base.sql("select * from acuerdo_constancia where acuerdo in (" + cuales + ")")
                .param(parametro)
                .query((f, n) -> new De<>(f.getObject("acuerdo", UUID.class), new Constancia(f.getObject("id", UUID.class),
                        Optional.ofNullable(f.getString("cargo")), Constancia.Medio.valueOf(f.getString("medio")),
                        f.getObject("fecha", LocalDate.class))))
                .list().stream().collect(groupingBy(De::acuerdo));
        record DeVersion(UUID acuerdo, int version) {
        }
        record ConVersion(DeVersion de, Conformidad conformidad) {
        }
        Map<DeVersion, List<ConVersion>> conformidades = base.sql(
                        "select * from acuerdo_conformidad where acuerdo in (" + cuales + ") order by registrada, institucion")
                .param(parametro)
                .query((f, n) -> new ConVersion(new DeVersion(f.getObject("acuerdo", UUID.class), f.getInt("version")),
                        new Conformidad(f.getObject("institucion", UUID.class),
                                Optional.ofNullable(f.getObject("constancia", UUID.class)),
                                new Firma(f.getObject("registrada_por", UUID.class), instante(f, "registrada")),
                                f.getObject("ratificada_por") == null ? Optional.empty()
                                        : Optional.of(new Firma(f.getObject("ratificada_por", UUID.class), instante(f, "ratificada"))))))
                .list().stream().collect(groupingBy(ConVersion::de));
        Map<UUID, List<De<VersionAcuerdo>>> versiones = base.sql(
                        "select * from acuerdo_version where acuerdo in (" + cuales + ") order by numero")
                .param(parametro)
                .query((f, n) -> {
                    UUID acuerdo = f.getObject("acuerdo", UUID.class);
                    int numero = f.getInt("numero");
                    return new De<>(acuerdo, new VersionAcuerdo(numero, Optional.ofNullable(f.getString("proposito")),
                            Optional.ofNullable(f.getObject("vencimiento", LocalDate.class)),
                            VersionAcuerdo.Estado.valueOf(f.getString("estado")), f.getObject("creada_por", UUID.class),
                            instante(f, "creada"),
                            conformidades.getOrDefault(new DeVersion(acuerdo, numero), List.of()).stream()
                                    .map(ConVersion::conformidad).toList()));
                })
                .list().stream().collect(groupingBy(De::acuerdo));
        return base.sql("select * from acuerdo where id in (" + cuales + ") order by creado desc, id").param(parametro)
                .query((f, n) -> {
                    UUID id = f.getObject("id", UUID.class);
                    return new Acuerdo(id, valores(partes, id), valores(versiones, id), valores(constancias, id),
                            Optional.ofNullable(f.getObject("baja", OffsetDateTime.class)).map(OffsetDateTime::toInstant),
                            f.getBoolean("borrado"));
                }).list();
    }

    private static <T> List<T> valores(Map<UUID, List<De<T>>> todos, UUID acuerdo) {
        return todos.getOrDefault(acuerdo, List.of()).stream().map(De::valor).toList();
    }

    private static Instant instante(ResultSet f, String columna) throws SQLException {
        return f.getObject(columna, OffsetDateTime.class).toInstant();
    }

    private static OffsetDateTime hora(Instant cuando) {
        return cuando.atOffset(ZoneOffset.UTC);
    }
}
