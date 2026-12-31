package ar.encomunidad.auditoria.postgres;

import ar.encomunidad.auditoria.CambioDeAcuerdo;
import ar.encomunidad.auditoria.CambioDeAcuerdo.Que;
import ar.encomunidad.auditoria.HistorialDeAcuerdos;
import ar.encomunidad.cuentas.Rol;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class HistorialDeAcuerdosEnPostgres implements HistorialDeAcuerdos {

    private final JdbcClient base;

    HistorialDeAcuerdosEnPostgres(JdbcClient base) {
        this.base = base;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(CambioDeAcuerdo c) {
        base.sql("""
                insert into cambio_de_acuerdo (id, acuerdo, que, version, institucion, constancia, usuario, rol, fecha)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(c.id(), c.acuerdo(), c.que().name(), c.version().orElse(null), c.institucion().orElse(null),
                        c.constancia().orElse(null), c.usuario(), c.rol().name(), c.fecha().atOffset(ZoneOffset.UTC))
                .update();
    }

    /** Por orden de registro: cargar y aceptar pueden tener la misma hora. */
    @Override
    @Transactional(readOnly = true)
    public List<CambioDeAcuerdo> de(UUID acuerdo) {
        return base.sql("select * from cambio_de_acuerdo where acuerdo = ? order by orden desc").param(acuerdo)
                .query((f, n) -> new CambioDeAcuerdo(f.getObject("id", UUID.class), acuerdo, Que.valueOf(f.getString("que")),
                        Optional.ofNullable(f.getObject("version", Integer.class)),
                        Optional.ofNullable(f.getObject("institucion", UUID.class)),
                        Optional.ofNullable(f.getObject("constancia", UUID.class)), f.getObject("usuario", UUID.class),
                        Rol.valueOf(f.getString("rol")), f.getObject("fecha", OffsetDateTime.class).toInstant()))
                .list();
    }
}
