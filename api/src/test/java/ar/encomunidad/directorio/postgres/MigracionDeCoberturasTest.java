package ar.encomunidad.directorio.postgres;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.BaseDePrueba;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** V5 llega a bases que ya se usan: con funciones, coberturas, propuestas de cada clase e historial. */
class MigracionDeCoberturasTest {

    private final BaseDePrueba.Conexion base = BaseDePrueba.nueva();

    @Test
    @DisplayName("V5 no cambia nada de lo que había, y respeta una función que ya estaba")
    void sobreUnaBaseEnUso() throws SQLException {
        migrar("4");
        try (Connection c = base.abrir()) {
            c.createStatement().execute("""
                    insert into localidad (nombre) values ('Norte');
                    insert into tipo values ('Salud');
                    insert into funcion values ('ninez', 'Niñez', true), ('servicio-local', 'Servicio local', true);
                    insert into institucion (id, nombre, tipo) values (@1, 'Sede (ficticia)', 'Salud');
                    insert into sede (id, localidad) values (@1, 'Norte');
                    insert into atencion values (@1, @1, @1, true);
                    insert into cobertura (id, atencion, funcion, vigencia) values (@1, @1, 'servicio-local', 'POR_CONFIRMAR');
                    insert into dato (id, institucion, campo, valor, vigencia) values (@1, @1, 'TELEFONO', '107', 'CONFIRMADO');
                    insert into usuario (id, correo, clave, rol, clave_temporal, activo)
                        values (@1, 'prueba@example.com', '{noop}x', 'REVISION', false, true);
                    insert into propuesta (id, autor, creada, estado, version, clase, fuente_nombre, nombre, localidad, tipo)
                        values (@1, @1, now(), 'PENDIENTE', 0, 'ALTA', 'Guía', 'Nueva (ficticia)', 'Norte', 'Salud');
                    insert into propuesta (id, autor, creada, estado, version, clase, fuente_nombre, institucion, atributo, valor,
                        valor_visto) values (@2, @1, now(), 'PENDIENTE', 0, 'ATRIBUTO', 'Guía', @1, 'NOMBRE', 'Otra', 'Sede (ficticia)');
                    insert into propuesta (id, autor, creada, estado, version, clase, fuente_nombre, institucion, dato)
                        values (@3, @1, now(), 'PENDIENTE', 0, 'AVISO', 'Aviso', @1, @1);
                    insert into propuesta (id, autor, creada, estado, version, clase, fuente_nombre, institucion, campo, valor,
                        resuelta_por, resuelta) values (@4, @1, now(), 'APROBADA', 1, 'DATO', 'Guía', @1, 'TELEFONO', '107', @1, now());
                    insert into propuesta (id, autor, creada, estado, version, clase, institucion, campo, resuelta_por, resuelta,
                        motivo) values (@5, @1, now(), 'RECHAZADA', 1, 'DATO', @1, 'TELEFONO', @1, now(), 'DATOS_DE_UNA_PERSONA');
                    insert into cambio (id, institucion, propuesta, que, valor_nuevo, vigencia, rol_del_revisor, revisor, autor, fecha,
                        fuente_nombre) values (@1, @1, @4, 'TELEFONO', '107', 'POR_CONFIRMAR', 'REVISION', @1, @1, now(), 'Guía');
                    """.replaceAll("@(\\d)", "'00000000-0000-4000-8000-00000000000$1'"));
            String antes = contenido(c);
            migrar("5");
            assertEquals(antes, contenido(c));
            assertTrue(existe(c, "funcion where codigo = 'servicio-local' and nombre = 'Servicio local' and siempre_visible"
                    + " and respaldo = 'servicio-zonal'"));
            assertTrue(existe(c, "funcion where codigo = 'servicio-zonal' and not siempre_visible and respaldo is null"));
        }
    }

    private void migrar(String version) {
        Flyway.configure().dataSource(base.url(), base.usuario(), base.clave()).target(version).load().migrate();
    }

    /** Sin las columnas que suma V5. */
    private static String contenido(Connection c) throws SQLException {
        try (ResultSet r = c.createStatement().executeQuery("""
                select (select jsonb_agg(to_jsonb(p) - array['funcion', 'localidades', 'retira'] order by id) from propuesta p)::text
                    || (select jsonb_agg(to_jsonb(h)) from cambio h)::text
                    || (select jsonb_agg(to_jsonb(k)) from cobertura k)::text
                    || (select jsonb_agg(to_jsonb(d)) from dato d)::text""")) {
            r.next();
            return r.getString(1);
        }
    }

    private static boolean existe(Connection c, String filas) throws SQLException {
        try (ResultSet r = c.createStatement().executeQuery("select exists (select from " + filas + ")")) {
            return r.next() && r.getBoolean(1);
        }
    }
}
