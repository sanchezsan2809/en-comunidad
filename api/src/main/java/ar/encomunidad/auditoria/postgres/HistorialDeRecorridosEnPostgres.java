package ar.encomunidad.auditoria.postgres;

import ar.encomunidad.auditoria.CambioDeRecorrido;
import ar.encomunidad.auditoria.CambioDeRecorrido.Que;
import ar.encomunidad.auditoria.HistorialDeRecorridos;
import ar.encomunidad.cuentas.Rol;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
class HistorialDeRecorridosEnPostgres implements HistorialDeRecorridos {

    private final JdbcClient base;

    HistorialDeRecorridosEnPostgres(JdbcClient base) {
        this.base = base;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(CambioDeRecorrido c) {
        base.sql("insert into cambio_de_recorrido (id, recorrido, que, usuario, rol, fecha) values (?, ?, ?, ?, ?, ?)")
                .params(c.id(), c.recorrido(), c.que().name(), c.usuario(), c.rol().name(), c.fecha().atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CambioDeRecorrido> de(UUID recorrido) {
        return base.sql("select * from cambio_de_recorrido where recorrido = ? order by orden desc").param(recorrido)
                .query((f, n) -> new CambioDeRecorrido(f.getObject("id", UUID.class), recorrido, Que.valueOf(f.getString("que")),
                        f.getObject("usuario", UUID.class), Rol.valueOf(f.getString("rol")),
                        f.getObject("fecha", OffsetDateTime.class).toInstant()))
                .list();
    }
}
