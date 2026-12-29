package ar.encomunidad.cuentas.postgres;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.BaseDePrueba;
import ar.encomunidad.BaseDePrueba.Conexion;
import ar.encomunidad.EnComunidadApplication;
import ar.encomunidad.cuentas.CuentaRechazada;
import ar.encomunidad.cuentas.CuentaRechazada.Motivo;
import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;

/** Levanta la aplicación completa sobre una base vacía en cada caso. */
@ExtendWith(OutputCaptureExtension.class)
class PrimeraCuentaTest {

    private static final String CORREO = "admin@example.com";
    private static final String CLAVE = "clave-de-arranque";

    private final Conexion conexion = BaseDePrueba.nueva();

    @Test
    @DisplayName("Sin las variables arranca sin cuentas y explica cómo crear la primera")
    void sinVariables(CapturedOutput salida) {
        try (ConfigurableApplicationContext api = levantar("", "")) {
            assertEquals(List.of(), api.getBean(Cuentas.class).todas());
        }
        assertTrue(salida.getAll().contains("ENCOMUNIDAD_ADMIN_CORREO y ENCOMUNIDAD_ADMIN_CLAVE"));
        assertFalse(salida.getAll().contains("generated security password"));
    }

    @Test
    @DisplayName("Con las variables la crea una sola vez, con la clave por cambiar")
    void unaSolaVez(CapturedOutput salida) {
        try (ConfigurableApplicationContext api = levantar(CORREO, CLAVE)) {
            Usuario creada = api.getBean(Cuentas.class).ingresar(CORREO, CLAVE).orElseThrow();
            assertEquals(Rol.ADMINISTRACION, creada.rol());
            assertTrue(creada.debeCambiarClave());
        }
        // Con cuentas, las variables no hacen nada: tampoco impiden arrancar si quedaron mal.
        try (ConfigurableApplicationContext api = levantar("otra@example.com", "")) {
            assertEquals(List.of(CORREO), api.getBean(Cuentas.class).todas().stream().map(Usuario::correo).toList());
        }
        assertFalse(salida.getAll().contains(CLAVE) || salida.getAll().contains(CORREO));
    }

    @ParameterizedTest
    @CsvSource({"admin@example.com, '', ENCOMUNIDAD_ADMIN_CLAVE", "'', clave-de-arranque, ENCOMUNIDAD_ADMIN_CORREO",
            "admin.example, clave-de-arranque, ENCOMUNIDAD_ADMIN_CORREO", "admin@example.com, cortita, ENCOMUNIDAD_ADMIN_CLAVE"})
    @DisplayName("Con una variable de menos o inválida no arranca, y dice cuál sin mostrar su valor")
    void invalidas(String correo, String clave, String culpable, CapturedOutput salida) {
        assertThrows(PrimeraCuentaInvalida.class, () -> levantar(correo, clave));
        assertTrue(salida.getAll().contains("No se pudo crear la primera cuenta"));
        assertTrue(salida.getAll().lines().anyMatch(l -> l.contains("primera cuenta") && l.contains(culpable)));
        for (String valor : List.of(correo, clave)) {
            assertFalse(!valor.isEmpty() && salida.getAll().contains(valor));
        }
    }

    @Test
    @DisplayName("No se puede desactivar ni degradar a la última administración activa")
    void ultimaAdministracion() {
        try (ConfigurableApplicationContext api = levantar(CORREO, CLAVE)) {
            Cuentas cuentas = api.getBean(Cuentas.class);
            UUID primera = cuentas.todas().getFirst().id();
            UUID segunda = cuentas.crear("segunda@example.com", Rol.ADMINISTRACION, Optional.empty()).usuario().id();
            cuentas.modificar(segunda, u -> u.conActivo(false), false);
            for (UnaryOperator<Usuario> cambio : List.<UnaryOperator<Usuario>>of(
                    u -> u.conActivo(false), u -> u.conRol(Rol.REVISION))) {
                assertEquals(Motivo.ULTIMA_ADMINISTRACION,
                        assertThrows(CuentaRechazada.class, () -> cuentas.modificar(primera, cambio, false)).motivo());
            }
            cuentas.modificar(segunda, u -> u.conActivo(true), false);
            assertEquals(Rol.CONSULTA, cuentas.modificar(primera, u -> u.conRol(Rol.CONSULTA), false).usuario().rol());
        }
    }

    @Test
    @DisplayName("Si las dos últimas administraciones se quitan el rol a la vez, queda una")
    void aLaVez() throws Exception {
        try (ConfigurableApplicationContext api = levantar(CORREO, CLAVE); ExecutorService hilos = Executors.newFixedThreadPool(2)) {
            Cuentas cuentas = api.getBean(Cuentas.class);
            cuentas.crear("segunda@example.com", Rol.ADMINISTRACION, Optional.empty());
            for (int vuelta = 0; vuelta < 20; vuelta++) {
                CountDownLatch largada = new CountDownLatch(1);
                List<Future<Boolean>> intentos = cuentas.todas().stream().map(u -> hilos.submit(() -> {
                    largada.await();
                    try {
                        cuentas.modificar(u.id(), x -> x.conRol(Rol.CONSULTA), false);
                        return true;
                    } catch (CuentaRechazada e) {
                        return false;
                    }
                })).toList();
                largada.countDown();
                assertTrue(intentos.get(0).get() ^ intentos.get(1).get(), "una sola pudo");
                assertEquals(1, cuentas.todas().stream().filter(Usuario::administra).count());
                cuentas.todas().forEach(u -> cuentas.modificar(u.id(), x -> x.conRol(Rol.ADMINISTRACION), false));
            }
        }
    }

    @Test
    @DisplayName("La sesión sobrevive a un reinicio")
    void reinicio() throws Exception {
        String cookie;
        try (ConfigurableApplicationContext api = levantar(CORREO, CLAVE)) {
            HttpResponse<String> antes = pedir(api, HttpRequest.newBuilder(), "");
            String csrf = valor(antes, "XSRF-TOKEN");
            HttpResponse<String> ingreso = pedir(api, HttpRequest.newBuilder().header("X-XSRF-TOKEN", csrf)
                    .header("Content-Type", "application/json")
                    .POST(BodyPublishers.ofString("{\"correo\": \"" + CORREO + "\", \"clave\": \"" + CLAVE + "\"}")),
                    "XSRF-TOKEN=" + csrf);
            assertEquals(200, ingreso.statusCode());
            cookie = "sesion=" + valor(ingreso, "sesion");
        }
        try (ConfigurableApplicationContext api = levantar("", "")) {
            assertTrue(pedir(api, HttpRequest.newBuilder(), cookie).body().contains(CORREO));
            // La base se cae: la sesión se lee antes de llegar a un controlador, y el error sale igual que los demás.
            api.getBean(HikariDataSource.class).close();
            HttpResponse<String> sinBase = pedir(api, HttpRequest.newBuilder(), cookie);
            assertEquals(503, sinBase.statusCode());
            assertTrue(sinBase.body().contains("directorio-no-disponible"));
        }
    }

    private static HttpResponse<String> pedir(ConfigurableApplicationContext api, HttpRequest.Builder pedido, String cookie)
            throws Exception {
        URI ruta = URI.create("http://localhost:" + api.getEnvironment().getProperty("local.server.port") + "/api/v1/sesion");
        try (HttpClient cliente = HttpClient.newHttpClient()) {
            return cliente.send(pedido.uri(ruta).header("Cookie", cookie).build(), BodyHandlers.ofString());
        }
    }

    private static String valor(HttpResponse<String> respuesta, String cookie) {
        return respuesta.headers().allValues("set-cookie").stream().filter(c -> c.startsWith(cookie + "="))
                .map(c -> c.substring(cookie.length() + 1, c.indexOf(';'))).findFirst().orElseThrow();
    }

    private ConfigurableApplicationContext levantar(String correo, String clave) {
        return new SpringApplicationBuilder(EnComunidadApplication.class)
                .run(conexion.argumentos("--server.port=0", "--encomunidad.directorio.ruta=classpath:directorio-demo.json",
                        "--encomunidad.admin.correo=" + correo, "--encomunidad.admin.clave=" + clave));
    }
}
