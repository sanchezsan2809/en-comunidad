package ar.encomunidad.recorridos.postgres;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ar.encomunidad.BaseDePrueba;
import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.recorridos.Edad;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Las reglas que cuida la base sobre los recorridos. Cada caso se deshace al terminar. */
class MigracionDeRecorridosTest {

    private static final BaseDePrueba.Conexion BASE = BaseDePrueba.nueva();

    private Connection c;

    @BeforeAll
    static void migrar() {
        migrar(BASE, "6");
    }

    /** Uno en cada estado: 1 publicado, 2 borrador y 3 retirado. */
    @BeforeEach
    void preparar() throws SQLException {
        c = BASE.abrir();
        c.setAutoCommit(false);
        ejecutar("insert into situacion values ('ficticia', 'Situación ficticia')");
        for (int i = 1; i <= 3; i++) {
            ejecutar(("insert into recorrido (id, situacion, version, estado, fuente_nombre) values (@N, 'ficticia', N, 'BORRADOR', 'Guía');"
                    + "insert into paso (id, recorrido, orden, accion, pagina) values (@N, @N, 1, 'Escuchar', 10);"
                    + "insert into paso_tener_a_mano values (@N, 1, 'Edad');"
                    + "insert into recorrido_cuidado values (@N, 1, 'Reservar la identidad', 11)").replace("N", "" + i));
        }
        ejecutar("update recorrido set estado = 'PUBLICADO', validado_por = 'Coordinación (ficticia)', validado = '2026-12-31' where version = 3");
        ejecutar("update recorrido set estado = 'RETIRADO' where version = 3");
        ejecutar("update recorrido set estado = 'PUBLICADO', validado_por = 'Coordinación (ficticia)', validado = '2026-12-31' where version = 1");
    }

    @AfterEach
    void deshacer() throws SQLException {
        c.rollback();
        c.close();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "dos publicados            | 23505 | update recorrido set estado = 'PUBLICADO', validado_por = 'X', validado = now() where version = 2",
            "publicado sin cargo       | 23514 | update recorrido set estado = 'PUBLICADO', validado = now() where version = 2",
            "publicado sin fecha       | 23514 | update recorrido set estado = 'PUBLICADO', validado_por = 'X' where version = 2",
            "publicado con cargo vacío | 23514 | update recorrido set estado = 'PUBLICADO', validado_por = ' ', validado = now() where version = 2",
            "borrador validado         | 23514 | update recorrido set validado_por = 'X', validado = now() where version = 2",
            "borrador a retirado       | 23514 | update recorrido set estado = 'RETIRADO', validado_por = 'X', validado = now() where version = 2",
            "publicado a borrador      | 23514 | update recorrido set estado = 'BORRADOR', validado_por = null, validado = null where version = 1",
            "retirado a publicado      | 23514 | update recorrido set estado = 'PUBLICADO' where version = 3",
            "empezar publicado         | 23514 | insert into recorrido values (@9, 'ficticia', 9, 'PUBLICADO', 'Guía', null, null, 'X', now())",
            "versión repetida          | 23505 | insert into recorrido (id, situacion, version, estado, fuente_nombre) values (@9, 'ficticia', 1, 'BORRADOR', 'Guía')",
            "otra fuente al publicado  | 23514 | update recorrido set fuente_nombre = 'Otra' where version = 1",
            "otra fuente al retirar    | 23514 | update recorrido set estado = 'RETIRADO', fuente_nombre = 'Otra' where version = 1",
            "borrar el publicado       | 23514 | delete from recorrido where version = 1",
            "cambiar un paso publicado | 23514 | update paso set accion = 'Otra cosa' where recorrido = @1",
            "sumar un paso publicado   | 23514 | insert into paso (id, recorrido, orden, accion, pagina) values (@9, @1, 2, 'Otra cosa', 10)",
            "borrar un paso retirado   | 23514 | delete from paso_tener_a_mano where paso = @3",
            "llevar un paso a otro     | 23514 | update paso set recorrido = @1, orden = 2 where recorrido = @2",
            "sacar un paso publicado   | 23514 | update paso set recorrido = @2, orden = 2 where recorrido = @1",
            "cambiar un cuidado        | 23514 | update recorrido_cuidado set texto = 'Otro' where recorrido = @1",
            "cambiar qué tener a mano  | 23514 | update paso_tener_a_mano set texto = 'Otro' where paso = @1",
            "función inexistente       | 23503 | update paso set destino = 'otra' where recorrido = @2",
            "paso sin página           | 23514 | update paso set pagina = 0 where recorrido = @2",
            "edad desconocida          | 23514 | update paso set edad = '17' where recorrido = @2",
            "paso repetido             | 23505 | insert into paso (id, recorrido, orden, accion, pagina) values (@9, @2, 1, 'Otra cosa', 10)"})
    @DisplayName("La base rechaza")
    void rechaza(String motivo, String estado, String sentencia) {
        assertEquals(estado, assertThrows(SQLException.class, () -> ejecutar(sentencia)).getSQLState(), motivo);
    }

    @Test
    @DisplayName("Un borrador se puede cambiar, y acepta los enumerados del dominio")
    void borrador() {
        assertDoesNotThrow(() -> {
            for (Edad edad : Edad.values()) {
                ejecutar("update paso set accion = 'Otra', edad = '" + edad + "' where recorrido = @2");
            }
            for (Gestion gestion : Gestion.values()) {
                ejecutar("update paso set gestion = '" + gestion + "' where recorrido = @2");
            }
            ejecutar("delete from paso_tener_a_mano where paso = @2");
            ejecutar("update recorrido_cuidado set texto = 'Otro' where recorrido = @2");
        });
    }

    @Test
    @DisplayName("V6 no cambia nada de una base en uso")
    void sobreUnaBaseEnUso() throws SQLException {
        BaseDePrueba.Conexion enUso = BaseDePrueba.nueva();
        migrar(enUso, "5");
        try (Connection otra = enUso.abrir()) {
            otra.createStatement().execute(conIds("""
                    insert into localidad (nombre) values ('Norte');
                    insert into tipo values ('Salud');
                    insert into institucion (id, nombre, tipo) values (@1, 'Sede (ficticia)', 'Salud');
                    insert into sede (id, localidad) values (@1, 'Norte');
                    insert into atencion values (@1, @1, @1, true);
                    insert into cobertura (id, atencion, funcion, vigencia) values (@1, @1, 'servicio-local', 'POR_CONFIRMAR');
                    insert into usuario (id, correo, clave, rol, clave_temporal, activo)
                        values (@1, 'prueba@example.com', '{noop}x', 'REVISION', false, true);
                    insert into propuesta (id, autor, creada, estado, version, clase, fuente_nombre, institucion, funcion, localidades,
                        retira, resuelta_por, resuelta)
                        values (@1, @1, now(), 'APROBADA', 1, 'COBERTURA', 'Guía', @1, 'servicio-local', '{}', false, @1, now());
                    insert into cambio (id, institucion, propuesta, que, valor_nuevo, vigencia, rol_del_revisor, revisor, autor, fecha,
                        fuente_nombre) values (@1, @1, @1, 'COBERTURA', 'Servicio Local: territorio sin informar', 'POR_CONFIRMAR',
                        'REVISION', @1, @1, now(), 'Guía');
                    """));
            String antes = contenido(otra);
            migrar(enUso, "6");
            assertEquals(antes, contenido(otra));
        }
    }

    private static String contenido(Connection c) throws SQLException {
        try (ResultSet r = c.createStatement().executeQuery("""
                select (select jsonb_agg(to_jsonb(p)) from propuesta p)::text || (select jsonb_agg(to_jsonb(h)) from cambio h)::text
                    || (select jsonb_agg(to_jsonb(k)) from cobertura k)::text
                    || (select jsonb_agg(to_jsonb(f) order by codigo) from funcion f)::text""")) {
            r.next();
            return r.getString(1);
        }
    }

    private static void migrar(BaseDePrueba.Conexion base, String version) {
        Flyway.configure().dataSource(base.url(), base.usuario(), base.clave()).target(version).load().migrate();
    }

    private void ejecutar(String sentencia) throws SQLException {
        c.createStatement().execute(conIds(sentencia));
    }

    private static String conIds(String sentencia) {
        return sentencia.replaceAll("@(\\d)", "'00000000-0000-4000-8000-00000000000$1'");
    }
}
