package ar.encomunidad.acuerdos.postgres;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ar.encomunidad.BaseDePrueba;
import java.sql.Connection;
import java.sql.SQLException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Las reglas que cuida la base sobre los acuerdos. Cada caso se deshace al terminar. */
class MigracionDeAcuerdosTest {

    private static final BaseDePrueba.Conexion BASE = BaseDePrueba.nueva();

    private Connection c;

    @BeforeAll
    static void migrar() {
        Flyway.configure().dataSource(BASE.url(), BASE.usuario(), BASE.clave()).target("7").load().migrate();
    }

    /** Entre 1 y 2, con una versión vigente, otra pendiente y una conformidad en cada una. */
    @BeforeEach
    void preparar() throws SQLException {
        c = BASE.abrir();
        c.setAutoCommit(false);
        ejecutar("insert into tipo values ('Salud')");
        for (int i = 1; i <= 3; i++) {
            ejecutar("insert into institucion (id, nombre, tipo) values (@" + i + ", 'Institución (ficticia)', 'Salud')");
        }
        ejecutar("insert into usuario (id, correo, clave, rol, clave_temporal, activo) values (@1, 'prueba@example.com', '{noop}x', 'CONSULTA', false, true)");
        ejecutar("insert into acuerdo values (@1, now())");
        ejecutar("insert into acuerdo_parte values (@1, 1, @1, 'Dirección', '107')");
        ejecutar("insert into acuerdo_parte values (@1, 2, @2, 'Dirección', '107')");
        ejecutar("insert into acuerdo_version values (@1, 1, 'Talleres', null, 'VIGENTE', @1, now()), (@1, 2, 'Otros', null, 'PENDIENTE', @1, now())");
        ejecutar("insert into acuerdo_constancia values (@1, @1, 'Dirección', 'NOTA', now())");
        ejecutar("insert into acuerdo_conformidad values (@1, 1, @1, null, @1, now()), (@1, 2, @1, @1, @1, now())");
        ejecutar("insert into cambio_de_acuerdo (id, acuerdo, que, usuario, rol, fecha) values (@1, @1, 'CARGA', @1, 'CONSULTA', now())");
    }

    @AfterEach
    void deshacer() throws SQLException {
        c.rollback();
        c.close();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "consigo misma              | 23505 | insert into acuerdo values (@2, now()); insert into acuerdo_parte values (@2, 1, @1, 'X', '1'), (@2, 2, @1, 'X', '1')",
            "una tercera parte          | 23505 | insert into acuerdo_parte values (@1, 2, @3, 'X', '1')",
            "un tercer lugar            | 23514 | insert into acuerdo_parte values (@1, 3, @3, 'X', '1')",
            "institución inexistente    | 23503 | insert into acuerdo values (@2, now()); insert into acuerdo_parte values (@2, 1, @9, 'X', '1')",
            "contacto sin vía           | 23514 | update acuerdo_parte set via = null where institucion = @1",
            "conformidad repetida       | 23505 | insert into acuerdo_conformidad values (@1, 1, @1, null, @1, now())",
            "conformidad de otra        | 23503 | insert into acuerdo_conformidad values (@1, 1, @3, null, @1, now())",
            "la misma constancia        | 23505 | insert into acuerdo_conformidad values (@1, 1, @2, @1, @1, now())",
            "ratificar sin constancia   | 23514 | update acuerdo_conformidad set ratificada_por = @1, ratificada = now() where version = 1",
            "ratificar sin fecha        | 23514 | update acuerdo_conformidad set ratificada_por = @1 where version = 2",
            "dos pendientes             | 23505 | insert into acuerdo_version values (@1, 3, 'X', null, 'PENDIENTE', @1, now())",
            "dos vigentes               | 23505 | update acuerdo_version set estado = 'VIGENTE' where numero = 2",
            "vencida como estado        | 23514 | insert into acuerdo_version values (@1, 3, 'X', null, 'VENCIDA', @1, now())",
            "editar el propósito        | 23514 | update acuerdo_version set proposito = 'Otro' where numero = 2",
            "editar el vencimiento      | 23514 | update acuerdo_version set vencimiento = now() where numero = 1",
            "vigente a pendiente        | 23514 | update acuerdo_version set estado = 'PENDIENTE' where numero = 1",
            "versión sin propósito      | 23514 | insert into acuerdo_version values (@1, 3, null, null, 'RECHAZADA', @1, now())",
            "constancia sin cargo       | 23514 | insert into acuerdo_constancia values (@2, @1, null, 'NOTA', now())",
            "constancia sin medio       | 23502 | insert into acuerdo_constancia values (@2, @1, 'X', null, now())",
            "constancia por otro medio  | 23514 | insert into acuerdo_constancia values (@2, @1, 'X', 'LLAMADO', now())",
            "constancia sin fecha       | 23502 | insert into acuerdo_constancia values (@2, @1, 'X', 'NOTA', null)",
            "borrado sin baja           | 23514 | update acuerdo set borrado = true",
            "borrar un acuerdo          | 23001 | delete from acuerdo",
            "cambiar el historial       | 23001 | update cambio_de_acuerdo set que = 'BAJA'",
            "borrar el historial        | 23001 | delete from cambio_de_acuerdo",
    })
    @DisplayName("La base rechaza lo que rompe una regla")
    void reglas(String caso, String codigo, String sql) {
        assertEquals(codigo, assertThrows(SQLException.class, () -> ejecutar(sql)).getSQLState());
    }

    private void ejecutar(String sql) throws SQLException {
        try (var s = c.createStatement()) {
            s.execute(sql.replaceAll("@(\\d)", "'00000000-0000-0000-0000-00000000000$1'"));
        }
    }
}
