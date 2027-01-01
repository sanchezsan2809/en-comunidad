package ar.encomunidad.recorridos.postgres;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ar.encomunidad.BaseDePrueba;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** V8 sobre una base que ya tiene un recorrido publicado. */
class MigracionDeEdicionTest {

    private static final String UNO = "'00000000-0000-4000-8000-000000000001'";

    @Test
    @DisplayName("V8 da una clave a cada paso sin cambiar lo publicado, que sigue sin poder cambiarse")
    void sobreUnaBaseEnUso() throws SQLException {
        BaseDePrueba.Conexion base = BaseDePrueba.nueva();
        migrar(base, "7");
        try (Connection c = base.abrir()) {
            ejecutar(c, """
                    insert into situacion values ('ficticia', 'Situación ficticia');
                    insert into recorrido (id, situacion, version, estado, fuente_nombre) values (UNO, 'ficticia', 1, 'BORRADOR', 'Guía');
                    insert into paso (id, recorrido, orden, accion, pagina) values
                        (gen_random_uuid(), UNO, 1, 'Escuchar', 10), (gen_random_uuid(), UNO, 2, 'Avisar', 11);
                    update recorrido set estado = 'PUBLICADO', validado_por = 'Coordinación (ficticia)', validado = '2026-12-31';
                    insert into usuario (id, correo, clave, rol, clave_temporal, activo)
                        values (UNO, 'prueba@example.com', '{noop}x', 'ADMINISTRACION', false, true)""");
            String antes = leer(c, "select (select to_jsonb(r) from recorrido r)::text"
                    + " || (select jsonb_agg(to_jsonb(p) order by orden) from paso p)::text");
            migrar(base, "8");
            assertEquals(antes, leer(c, "select (select to_jsonb(r) - 'edicion' from recorrido r)::text"
                    + " || (select jsonb_agg(to_jsonb(p) - 'clave' order by orden) from paso p)::text"));
            assertEquals("1", leer(c, "select edicion from recorrido"));
            assertNotEquals(leer(c, "select clave from paso where orden = 1"), leer(c, "select clave from paso where orden = 2"));

            rechaza(c, "23514", "update paso set clave = gen_random_uuid()");
            rechaza(c, "23514", "update recorrido set edicion = 2");
            ejecutar(c, "insert into cambio_de_recorrido (id, recorrido, que, usuario, rol, fecha)"
                    + " values (UNO, UNO, 'PUBLICACION', UNO, 'ADMINISTRACION', now())");
            rechaza(c, "23001", "update cambio_de_recorrido set que = 'RETIRO'");
            rechaza(c, "23001", "delete from cambio_de_recorrido");
            ejecutar(c, "update recorrido set estado = 'RETIRADO'");
        }
    }

    @Test
    @DisplayName("Un paso no está dos veces en el mismo recorrido")
    void claveRepetida() throws SQLException {
        BaseDePrueba.Conexion base = BaseDePrueba.nueva();
        migrar(base, "8");
        try (Connection c = base.abrir()) {
            ejecutar(c, "insert into situacion values ('ficticia', 'Situación ficticia');"
                    + "insert into recorrido (id, situacion, version, estado, fuente_nombre) values (UNO, 'ficticia', 1, 'BORRADOR', 'Guía')");
            rechaza(c, "23505", "insert into paso (id, recorrido, orden, accion, pagina, clave) values"
                    + " (gen_random_uuid(), UNO, 1, 'A', 1, UNO), (gen_random_uuid(), UNO, 2, 'B', 1, UNO)");
            rechaza(c, "23514", "update recorrido set edicion = 0");
        }
    }

    private static void rechaza(Connection c, String estado, String sentencia) {
        assertEquals(estado, assertThrows(SQLException.class, () -> ejecutar(c, sentencia)).getSQLState(), sentencia);
    }

    private static void ejecutar(Connection c, String sentencia) throws SQLException {
        c.createStatement().execute(sentencia.replace("UNO", UNO));
    }

    private static String leer(Connection c, String consulta) throws SQLException {
        try (ResultSet r = c.createStatement().executeQuery(consulta)) {
            r.next();
            return r.getString(1);
        }
    }

    private static void migrar(BaseDePrueba.Conexion base, String version) {
        Flyway.configure().dataSource(base.url(), base.usuario(), base.clave()).target(version).load().migrate();
    }
}
