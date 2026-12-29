package ar.encomunidad;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.yaml.snakeyaml.Yaml;

/**
 * Un solo PostgreSQL para todas las pruebas, con una base vacía para cada aplicación que se levanta. Usa la imagen y las
 * opciones de compose.yml: se prueba lo mismo que se ejecuta.
 */
@TestConfiguration(proxyBeanMethods = false)
public class BaseDePrueba {

    private static final PostgreSQLContainer SERVIDOR = iniciar();
    private static final AtomicInteger CREADAS = new AtomicInteger();

    /** Dirección de una base recién creada. */
    public record Conexion(String url, String usuario, String clave) implements JdbcConnectionDetails {

        @Override
        public String getJdbcUrl() {
            return url;
        }

        @Override
        public String getUsername() {
            return usuario;
        }

        @Override
        public String getPassword() {
            return clave;
        }

        public Connection abrir() throws SQLException {
            return DriverManager.getConnection(url, usuario, clave);
        }

        /** Para levantar la aplicación a mano, sin las anotaciones de prueba. */
        public String[] argumentos(String... otros) {
            List<String> todos = new ArrayList<>(List.of("--spring.datasource.url=" + url,
                    "--spring.datasource.username=" + usuario, "--spring.datasource.password=" + clave));
            todos.addAll(List.of(otros));
            return todos.toArray(String[]::new);
        }
    }

    @Bean
    Conexion conexion() {
        return nueva();
    }

    public static Conexion nueva() {
        String nombre = "prueba" + CREADAS.incrementAndGet();
        try (Connection c = DriverManager.getConnection(SERVIDOR.getJdbcUrl(), SERVIDOR.getUsername(), SERVIDOR.getPassword())) {
            c.createStatement().execute("CREATE DATABASE " + nombre);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return new Conexion(SERVIDOR.getJdbcUrl().replace("/" + SERVIDOR.getDatabaseName(), "/" + nombre),
                SERVIDOR.getUsername(), SERVIDOR.getPassword());
    }

    /** Lo que registró el servidor de la base. */
    public static String registros() {
        return SERVIDOR.getLogs();
    }

    @SuppressWarnings({"unchecked", "resource"})
    private static PostgreSQLContainer iniciar() {
        try {
            Map<String, Map<String, Map<String, Object>>> compose =
                    new Yaml().load(Files.readString(Path.of("../compose.yml")));
            Map<String, Object> base = compose.get("services").get("base");
            List<String> comando = (List<String>) base.get("command");
            PostgreSQLContainer servidor = new PostgreSQLContainer((String) base.get("image"))
                    .withCommand(comando.toArray(String[]::new));
            servidor.start();
            return servidor;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
