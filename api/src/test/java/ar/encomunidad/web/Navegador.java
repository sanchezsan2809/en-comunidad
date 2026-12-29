package ar.encomunidad.web;

import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Hace lo mismo que la web, contra el servidor real: guarda las cookies y repite el token de CSRF en una cabecera.
 * MockMvc no sirve, porque sin servidor Spring no aplica la configuración de la cookie de la sesión.
 */
final class Navegador {

    static final String CLAVE = "clave de prueba ñandú";
    private static final HttpClient CLIENTE = HttpClient.newHttpClient();
    private static final AtomicInteger CUENTAS = new AtomicInteger();

    private final int puerto;
    final Map<String, String> cookies = new LinkedHashMap<>();

    /** @param cookies las que manda la respuesta, con sus atributos */
    record Respuesta(int estado, JsonNode cuerpo, List<String> cookies) {

        String codigo() {
            return cuerpo.path("codigo").asString("");
        }
    }

    Navegador(int puerto) {
        this.puerto = puerto;
    }

    /** Cuenta nueva, con la clave {@link #CLAVE}. */
    static Usuario crear(Cuentas cuentas, Rol rol) {
        Cuentas.Resultado nueva = cuentas.crear("prueba" + CUENTAS.incrementAndGet() + "@example.com", rol, Optional.empty());
        return cuentas.cambiarClave(nueva.usuario().id(), nueva.claveTemporal().orElseThrow(), CLAVE, "");
    }

    static Navegador con(int puerto, Usuario usuario) throws Exception {
        Navegador navegador = new Navegador(puerto);
        int estado = navegador.ingresar(usuario.correo(), CLAVE).estado;
        if (estado != 200) {
            throw new AssertionError("No pudo ingresar: " + estado);
        }
        return navegador;
    }

    Respuesta ingresar(String correo, String clave) throws Exception {
        return pedir("POST", "/api/v1/sesion", Map.of("correo", correo, "clave", clave));
    }

    Respuesta pedir(String metodo, String ruta) throws Exception {
        return pedir(metodo, ruta, null);
    }

    Respuesta pedir(String metodo, String ruta, Object cuerpo) throws Exception {
        if (!metodo.equals("GET") && !cookies.containsKey("XSRF-TOKEN")) {
            pedir("GET", "/api/v1/sesion");
        }
        return enviar(metodo, ruta, cuerpo, Optional.ofNullable(cookies.get("XSRF-TOKEN")));
    }

    Respuesta enviar(String metodo, String ruta, Object cuerpo, Optional<String> csrf) throws Exception {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .method(metodo, cuerpo == null ? BodyPublishers.noBody()
                        : BodyPublishers.ofString(JsonMapper.shared().writeValueAsString(cuerpo)))
                .header("Content-Type", "application/json");
        if (!cookies.isEmpty()) {
            pedido.header("Cookie", cookies.entrySet().stream().map(c -> c.getKey() + "=" + c.getValue())
                    .collect(Collectors.joining("; ")));
        }
        csrf.ifPresent(token -> pedido.header("X-XSRF-TOKEN", token));
        HttpResponse<String> respuesta = CLIENTE.send(pedido.build(), BodyHandlers.ofString());
        List<String> recibidas = respuesta.headers().allValues("Set-Cookie");
        for (String cookie : recibidas) {
            String nombre = cookie.substring(0, cookie.indexOf('='));
            if (cookie.contains("Max-Age=0")) {
                cookies.remove(nombre);
            } else {
                cookies.put(nombre, cookie.substring(nombre.length() + 1, cookie.indexOf(';')));
            }
        }
        JsonNode leido = respuesta.body().startsWith("{") ? JsonMapper.shared().readTree(respuesta.body())
                : JsonMapper.shared().createObjectNode();
        return new Respuesta(respuesta.statusCode(), leido, recibidas);
    }
}
