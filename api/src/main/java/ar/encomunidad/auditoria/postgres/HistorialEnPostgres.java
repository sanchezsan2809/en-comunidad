package ar.encomunidad.auditoria.postgres;

import ar.encomunidad.auditoria.Cambio;
import ar.encomunidad.auditoria.Historial;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Vigencia;
import java.net.URI;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Con SQL y sin entidad: una fila que nunca cambia no necesita que Hibernate la siga. */
@Repository
class HistorialEnPostgres implements Historial {

    private final JdbcClient base;

    HistorialEnPostgres(JdbcClient base) {
        this.base = base;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(Cambio c) {
        base.sql("""
                insert into cambio (id, institucion, propuesta, que, valor_anterior, valor_nuevo, vigencia, fuente_nombre,
                    fuente_enlace, fuente_fecha, autor, revisor, rol_del_revisor, fecha)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""")
                .params(c.id(), c.institucion(), c.propuesta(), c.que(), c.valorAnterior().orElse(null),
                        c.valorNuevo().orElse(null), c.vigencia().name(), c.fuente().nombre(),
                        c.fuente().enlace().map(URI::toString).orElse(null), c.fuente().fecha().map(Fecha::iso).orElse(null),
                        c.autor(), c.revisor(), c.rolDelRevisor().name(), c.fecha().atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Cambio> de(UUID institucion) {
        return base.sql("select * from cambio where institucion = ? order by fecha desc, id").param(institucion)
                .query((fila, n) -> cambio(fila)).list();
    }

    private static Cambio cambio(ResultSet f) throws SQLException {
        Fuente fuente = new Fuente(f.getString("fuente_nombre"), Optional.ofNullable(f.getString("fuente_enlace")).map(URI::create),
                Optional.ofNullable(f.getString("fuente_fecha")).map(Fecha::new));
        return new Cambio(f.getObject("id", UUID.class), f.getObject("institucion", UUID.class),
                f.getObject("propuesta", UUID.class), f.getString("que"), Optional.ofNullable(f.getString("valor_anterior")),
                Optional.ofNullable(f.getString("valor_nuevo")), Vigencia.Estado.valueOf(f.getString("vigencia")), fuente,
                f.getObject("autor", UUID.class), f.getObject("revisor", UUID.class), Rol.valueOf(f.getString("rol_del_revisor")),
                f.getObject("fecha", OffsetDateTime.class).toInstant());
    }
}
