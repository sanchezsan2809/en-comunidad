package ar.encomunidad.directorio.postgres;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ar.encomunidad.BaseDePrueba;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** V9 llega a bases que ya se usan. */
class MigracionDeFuncionesDistritalesTest {

    private final BaseDePrueba.Conexion base = BaseDePrueba.nueva();

    @Test
    @DisplayName("V9 marca las distritales sin cambiar lo que había, tampoco una función que el directorio ya traía")
    void sobreUnaBaseEnUso() throws SQLException {
        migrar("8");
        try (Connection c = base.abrir()) {
            c.createStatement().execute("""
                    insert into localidad (nombre) values ('Norte');
                    insert into tipo values ('Salud');
                    insert into funcion (codigo, nombre, siempre_visible) values ('mediacion', 'MEDIACIÓN', true);
                    insert into institucion (id, nombre, tipo) values (@1, 'Sede (ficticia)', 'Salud');
                    insert into sede (id, localidad) values (@1, 'Norte');
                    insert into atencion values (@1, @1, @1, true);
                    insert into cobertura (id, atencion, funcion, vigencia) values (@1, @1, 'mediacion', 'POR_CONFIRMAR');
                    insert into usuario (id, correo, clave, rol, clave_temporal, activo)
                        values (@1, 'prueba@example.com', '{noop}x', 'REVISION', false, true);
                    insert into propuesta (id, autor, creada, estado, version, clase, fuente_nombre, institucion, funcion,
                        localidades, retira) values (@1, @1, now(), 'PENDIENTE', 0, 'COBERTURA', 'Guía', @1,
                        'servicio-local', '{Norte}', false);
                    insert into propuesta (id, autor, creada, estado, version, clase, fuente_nombre, institucion, campo, valor,
                        resuelta_por, resuelta) values (@2, @1, now(), 'APROBADA', 1, 'DATO', 'Guía', @1, 'TELEFONO', '107', @1, now());
                    insert into cambio (id, institucion, propuesta, que, valor_nuevo, vigencia, rol_del_revisor, revisor, autor, fecha,
                        fuente_nombre) values (@1, @1, @2, 'TELEFONO', '107', 'POR_CONFIRMAR', 'REVISION', @1, @1, now(), 'Guía');
                    """.replaceAll("@(\\d)", "'00000000-0000-4000-8000-00000000000$1'"));
            String antes = contenido(c);
            migrar("9");
            assertEquals(antes, contenido(c));
            assertEquals("defensoria-del-pueblo,inspeccion-de-nivel-o-modalidad,"
                            + "inspeccion-de-psicologia-comunitaria-y-pedagogia-social,jefatura-distrital-de-educacion,mediacion",
                    leer(c, "select string_agg(codigo, ',' order by codigo) from funcion where distrital"));
            assertEquals("MEDIACIÓN", leer(c, "select nombre from funcion where codigo = 'mediacion' and siempre_visible"));
            assertEquals("Defensoría del Pueblo",
                    leer(c, "select nombre from funcion where codigo = 'defensoria-del-pueblo' and not siempre_visible"));
        }
    }

    private void migrar(String version) {
        Flyway.configure().dataSource(base.url(), base.usuario(), base.clave()).target(version).load().migrate();
    }

    private static String contenido(Connection c) throws SQLException {
        return leer(c, """
                select (select jsonb_agg(to_jsonb(p) order by id) from propuesta p)::text
                    || (select jsonb_agg(to_jsonb(h)) from cambio h)::text
                    || (select jsonb_agg(to_jsonb(k)) from cobertura k)::text
                    || (select jsonb_agg(to_jsonb(f) - 'distrital' order by codigo) from funcion f
                        where codigo <> 'defensoria-del-pueblo')::text""");
    }

    private static String leer(Connection c, String consulta) throws SQLException {
        try (ResultSet r = c.createStatement().executeQuery(consulta)) {
            r.next();
            return r.getString(1);
        }
    }
}
