package ar.encomunidad.directorio.postgres;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ar.encomunidad.BaseDePrueba;
import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.directorio.Precision;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.red.Necesidad;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Savepoint;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Las reglas que cuida la base, aunque la aplicación se equivoque. Cada caso se deshace al terminar. */
class EsquemaTest {

    private static final BaseDePrueba.Conexion BASE = BaseDePrueba.nueva();

    private Connection c;

    @BeforeAll
    static void migrar() {
        Flyway.configure().dataSource(BASE.url(), BASE.usuario(), BASE.clave()).load().migrate();
    }

    @BeforeEach
    void preparar() throws SQLException {
        c = BASE.abrir();
        c.setAutoCommit(false);
        ejecutar("insert into localidad (nombre) values ('Norte')");
        ejecutar("insert into tipo values ('Salud')");
        ejecutar("insert into funcion values ('ninez', 'Niñez', true)");
        ejecutar("insert into institucion (id, nombre, tipo) values (" + id(1) + ", 'Sede (ficticia)', 'Salud')");
        ejecutar("insert into sede (id, localidad) values (" + id(1) + ", 'Norte'), (" + id(2) + ", 'Norte')");
        ejecutar("insert into atencion values (" + id(1) + ", " + id(1) + ", " + id(1) + ", true)");
        ejecutar("insert into fuente (id, nombre) values (" + id(1) + ", 'Guía ficticia')");
        ejecutar("insert into institucion (id, nombre, tipo) values (" + id(2) + ", 'Otra (ficticia)', 'Salud')");
        ejecutar("insert into dato (id, institucion, campo, valor, vigencia) values (" + id(1) + ", " + id(1)
                + ", 'TELEFONO', '107', 'CONFIRMADO')");
        ejecutar("insert into usuario (id, correo, clave, rol, clave_temporal, activo) values (" + id(1)
                + ", 'prueba@example.com', '{noop}x', 'CONSULTA', false, true)");
    }

    @AfterEach
    void deshacer() throws SQLException {
        c.rollback();
        c.close();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "latitud sin longitud        | 23514 | insert into sede (id, localidad, latitud) values (@3, 'Norte', -34.4)",
            "latitud fuera de rango      | 23514 | insert into sede (id, localidad, latitud, longitud) values (@3, 'Norte', -134, -58)",
            "precisión sin punto         | 23514 | insert into sede (id, localidad, precision_del_punto) values (@3, 'Norte', 'FUENTE')",
            "localidad inexistente       | 23503 | insert into sede (id, localidad) values (@3, 'Oeste')",
            "fuente repetida con vacíos  | 23505 | insert into fuente (id, nombre) values (@3, 'Guía ficticia')",
            "enlace que no es web        | 23514 | insert into fuente (id, nombre, enlace) values (@3, 'Otra', 'javascript:alert(1)')",
            "fecha con otro formato      | 23514 | insert into fuente (id, nombre, fecha) values (@3, 'Otra', '24/11/2026')",
            "dos atenciones principales  | 23505 | insert into atencion values (@3, @1, @2, true)",
            "la misma sede dos veces     | 23505 | insert into atencion values (@3, @1, @1, false)",
            "función repetida            | 23505 | insert into cobertura (id, atencion, funcion, vigencia) values (@3, @1, 'ninez', 'CONFIRMADO'), (@4, @1, 'ninez', 'CONFIRMADO')",
            "dato sin institución        | 23503 | insert into dato (id, institucion, campo, valor, vigencia) values (@3, @9, 'TELEFONO', '0', 'CONFIRMADO')",
            "dato vacío                  | 23514 | insert into dato (id, institucion, campo, valor, vigencia) values (@3, @1, 'TELEFONO', ' ', 'CONFIRMADO')",
            "campo desconocido           | 23514 | insert into dato (id, institucion, campo, valor, vigencia) values (@3, @1, 'CELULAR', '0', 'CONFIRMADO')",
            "asignación sin recursero    | 23503 | insert into institucion_recursero_localidad values (@1, 'derqui', 'Norte')",
            "perímetro que no es JSON    | 23514 | insert into localidad values ('Sur', 'hola')",
            "propuesta sin autor         | 23502 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, campo, valor) values (@3, null, now(), 'PENDIENTE', 0, 'Guía', 'DATO', @1, 'TELEFONO', '107')",
            "propuesta sin fecha         | 23502 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, campo, valor) values (@3, @1, null, 'PENDIENTE', 0, 'Guía', 'DATO', @1, 'TELEFONO', '107')",
            "propuesta sin fuente        | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, campo, valor) values (@3, @1, now(), 'PENDIENTE', 0, null, 'DATO', @1, 'TELEFONO', '107')",
            "propuesta con fuente vacía  | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, campo, valor) values (@3, @1, now(), 'PENDIENTE', 0, ' ', 'DATO', @1, 'TELEFONO', '107')",
            "estado desconocido          | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, campo, valor) values (@3, @1, now(), 'PUBLICADA', 0, 'Guía', 'DATO', @1, 'TELEFONO', '107')",
            "datos pedidos sin pedido    | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, campo, valor) values (@3, @1, now(), 'CON_DATOS_PEDIDOS', 0, 'Guía', 'DATO', @1, 'TELEFONO', '107')",
            "corrección sin valor        | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, campo) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'DATO', @1, 'TELEFONO')",
            "corrección sin institución  | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, campo, valor) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'DATO', 'TELEFONO', '107')",
            "campo que no se propone     | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, campo, valor) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'DATO', @1, 'FUNCION', 'x')",
            "atributo con campo          | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, campo, valor, atributo) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'ATRIBUTO', @1, 'TELEFONO', '107', 'NOMBRE')",
            "alta con institución        | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, nombre, localidad, tipo) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'ALTA', @1, 'X', 'Norte', 'Salud')",
            "alta sin tipo               | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, nombre, localidad) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'ALTA', 'X', 'Norte')",
            "aviso sin dato              | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'AVISO', @1)",
            "aviso con valor             | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, dato, valor) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'AVISO', @1, @1, 'x')",
            "dato de otra institución    | 23503 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, dato) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'AVISO', @2, @1)",
            "respaldo en sí misma        | 23514 | update funcion set respaldo = codigo where codigo = 'ninez'",
            "respaldo que ya tiene otro  | 23514 | update funcion set respaldo = 'servicio-local' where codigo = 'ninez'",
            "respaldo de quien ya lo es  | 23514 | update funcion set respaldo = 'ninez' where codigo = 'servicio-zonal'",
            "cobertura sin función       | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, localidades, retira) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'COBERTURA', @1, null, false)",
            "cobertura sin territorio    | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, funcion, retira) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'COBERTURA', @1, 'ninez', false)",
            "cobertura sin decir si retira| 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, funcion, localidades) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'COBERTURA', @1, 'ninez', '{}')",
            "retiro con localidades      | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, funcion, localidades, retira) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'COBERTURA', @1, 'ninez', '{Norte}', true)",
            "localidad vacía             | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, funcion, localidades, retira) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'COBERTURA', @1, 'ninez', '{NULL}', false)",
            "función en un aviso         | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, dato, funcion, localidades) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'AVISO', @1, @1, 'ninez', '{}')",
            "alta que retira             | 23514 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, nombre, localidad, tipo, retira) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'ALTA', null, 'X', 'Norte', 'Salud', true)",
            "función inexistente         | 23503 | insert into propuesta (id, autor, creada, estado, version, fuente_nombre, clase, institucion, funcion, localidades, retira) values (@3, @1, now(), 'PENDIENTE', 0, 'Guía', 'COBERTURA', @1, 'otra', '{}', false)",
            "institución con sedes       | 23503 | delete from institucion"})
    @DisplayName("La base rechaza")
    void rechaza(String motivo, String estado, String sentencia) {
        String conIds = sentencia.replaceAll("@(\\d)", "'00000000-0000-4000-8000-00000000000$1'");
        assertEquals(estado, assertThrows(SQLException.class, () -> ejecutar(conIds)).getSQLState(), motivo);
    }

    @Test
    @DisplayName("Acepta todos los valores de los enumerados del dominio")
    void enumerados() {
        assertDoesNotThrow(() -> {
            for (Campo campo : Campo.values()) {
                ejecutar("insert into dato (id, institucion, campo, valor, vigencia) values (gen_random_uuid(), " + id(1)
                        + ", '" + campo + "', 'x', 'CONFIRMADO')");
            }
            for (Vigencia.Estado estado : Vigencia.Estado.values()) {
                ejecutar("update dato set vigencia = '" + estado + "'");
            }
            for (Necesidad necesidad : Necesidad.values()) {
                ejecutar("insert into institucion_necesidad values (" + id(1) + ", '" + necesidad + "')");
            }
            for (Gestion gestion : Gestion.values()) {
                ejecutar("update institucion set gestion = '" + gestion + "'");
            }
            for (Precision precision : Precision.values()) {
                ejecutar("update sede set latitud = 0, longitud = 0, precision_del_punto = '" + precision + "'");
            }
        });
    }

    @Test
    @DisplayName("Al rechazar una propuesta se puede borrar lo propuesto, y solo entonces (ADR 14)")
    void borrarLoPropuesto() throws SQLException {
        ejecutar("insert into propuesta (id, autor, creada, estado, version, clase, institucion, campo, valor, fuente_nombre)"
                + " values (" + id(3) + ", " + id(1) + ", now(), 'PENDIENTE', 0, 'DATO', " + id(1) + ", 'TELEFONO', '107', 'Guía')");
        String rechazo = "update propuesta set estado = 'RECHAZADA', resuelta_por = autor, resuelta = now(), motivo = ";
        // Sin borrar nada, no se puede decir que tenía datos de una persona. Y con otro motivo no se borra.
        rechazada("23514", rechazo + "'DATOS_DE_UNA_PERSONA'");
        rechazada("23514", rechazo + "'YA_FIGURA', valor = null, fuente_nombre = null");
        rechazada("23514", rechazo + "null");
        rechazada("23514", "update propuesta set estado = 'APROBADA'");
        ejecutar(rechazo + "'DATOS_DE_UNA_PERSONA', valor = null, fuente_nombre = null");
        rechazada("23514", "update propuesta set estado = 'PENDIENTE', resuelta_por = null, resuelta = null, motivo = null");
    }

    @Test
    @DisplayName("Con datos de una persona tampoco queda la función propuesta, sus localidades ni si se retiraba (ADR 14)")
    void borrarLaCobertura() throws SQLException {
        ejecutar("insert into propuesta (id, autor, creada, estado, version, clase, institucion, funcion, localidades, retira,"
                + " valor_visto, fuente_nombre) values (" + id(3) + ", " + id(1) + ", now(), 'PENDIENTE', 0, 'COBERTURA', "
                + id(1) + ", 'ninez', '{Norte}', false, 'Niñez: Sur', 'Guía')");
        String rechazo = "update propuesta set estado = 'RECHAZADA', resuelta_por = autor, resuelta = now(),"
                + " motivo = 'DATOS_DE_UNA_PERSONA', fuente_nombre = null, valor_visto = null";
        rechazada("23514", rechazo);
        rechazada("23514", rechazo + ", funcion = null, localidades = null");
        rechazada("23514", rechazo + ", retira = null");
        ejecutar(rechazo + ", funcion = null, localidades = null, retira = null");
    }

    @Test
    @DisplayName("El historial no se edita ni se borra, y exige autor, fecha y fuente (RNF-06)")
    void historialIntacto() throws SQLException {
        ejecutar("insert into propuesta (id, autor, creada, estado, version, clase, institucion, campo, valor, fuente_nombre)"
                + " values (" + id(3) + ", " + id(1) + ", now(), 'PENDIENTE', 0, 'DATO', " + id(1) + ", 'TELEFONO', '107', 'Guía')");
        String cambio = "insert into cambio (id, institucion, propuesta, que, valor_nuevo, vigencia, rol_del_revisor, revisor,"
                + " autor, fecha, fuente_nombre) values (" + id(4) + ", " + id(1) + ", " + id(3)
                + ", 'TELEFONO', '107', 'POR_CONFIRMAR', 'REVISION', " + id(1) + ", ";
        rechazada("23502", cambio + "null, now(), 'Guía')");
        rechazada("23502", cambio + id(1) + ", null, 'Guía')");
        rechazada("23502", cambio + id(1) + ", now(), null)");
        ejecutar(cambio + id(1) + ", now(), 'Guía')");
        rechazada("23505", cambio.replace(id(4), id(5)) + id(1) + ", now(), 'Guía')");
        rechazada("23001", "update cambio set valor_nuevo = '911'");
        rechazada("23001", "delete from cambio");
        rechazada("23001", "truncate cambio");
    }

    /** Después de un error, PostgreSQL no acepta más sentencias: por eso se vuelve al punto anterior. */
    private void rechazada(String estado, String sentencia) throws SQLException {
        Savepoint antes = c.setSavepoint();
        assertEquals(estado, assertThrows(SQLException.class, () -> ejecutar(sentencia)).getSQLState(), sentencia);
        c.rollback(antes);
    }

    private void ejecutar(String sentencia) throws SQLException {
        c.createStatement().execute(sentencia);
    }

    private static String id(int n) {
        return "'00000000-0000-4000-8000-00000000000" + n + "'";
    }
}
