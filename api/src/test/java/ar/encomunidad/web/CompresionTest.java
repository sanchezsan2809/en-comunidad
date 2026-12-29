package ar.encomunidad.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.BaseDePrueba;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;

/** Necesita el servidor real: MockMvc no pasa por la compresión. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "encomunidad.directorio.ruta=classpath:directorio-demo.json")
@Import(BaseDePrueba.class)
class CompresionTest {

    @Value("${local.server.port}")
    private int puerto;

    @Test
    @DisplayName("El directorio viaja comprimido si el navegador lo acepta")
    void comprimido() throws Exception {
        URI ruta = URI.create("http://localhost:" + puerto + "/api/v1/instituciones");
        try (HttpClient cliente = HttpClient.newHttpClient()) {
            HttpResponse<byte[]> comprimida = cliente.send(
                    HttpRequest.newBuilder(ruta).header("Accept-Encoding", "gzip").build(), BodyHandlers.ofByteArray());
            HttpResponse<byte[]> normal = cliente.send(HttpRequest.newBuilder(ruta).build(), BodyHandlers.ofByteArray());
            assertEquals("gzip", comprimida.headers().firstValue("Content-Encoding").orElse(""));
            assertTrue(comprimida.body().length < normal.body().length / 2);
        }
    }
}
