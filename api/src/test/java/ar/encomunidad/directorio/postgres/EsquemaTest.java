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

    private void ejecutar(String sentencia) throws SQLException {
        c.createStatement().execute(sentencia);
    }

    private static String id(int n) {
        return "'00000000-0000-4000-8000-00000000000" + n + "'";
    }
}
