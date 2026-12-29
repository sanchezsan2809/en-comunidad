package ar.encomunidad.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import ar.encomunidad.red.Necesidad;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Los mismos casos que ParidadConMvpTest, pero a través de la API y con la demostración en PostgreSQL. */
@PruebaHttp
class ParidadPorHttpTest {

    private static final Path CASOS = Path.of("src/test/resources/paridad/casos.tsv");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper json;

    @Test
    @DisplayName("Los 120 casos del MVP dan las mismas instituciones, metros y red esencial por HTTP")
    void mismosResultados() throws Exception {
        List<String[]> casos = Files.readAllLines(CASOS).stream().skip(1).map(l -> l.split("\t", -1)).toList();
        assertEquals(120, casos.size());
        for (String[] c : casos) {
            comparar(c);
        }
    }

    private void comparar(String[] c) throws Exception {
        String caso = String.join(" | ", Arrays.copyOf(c, 5));
        JsonNode red = json.readTree(mvc.perform(pedido(c)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));

        assertEquals(esperado(c[5]), obtenido(red.at("/efectores")), "Efectores: " + caso);
        Map<String, String> esencial = obtenido(red.at("/redEsencial/principales"));
        esencial.putAll(obtenido(red.at("/redEsencial/otrasSedes")));
        assertEquals(esperado(c[6]), esencial, "Red esencial: " + caso);
        // Sin punto de origen no hay distancia para elegir la sede principal, igual que en ParidadConMvpTest.
        if (red.at("/origen/punto").isObject()) {
            assertEquals(esperado(c[7]), obtenido(red.at("/redEsencial/principales")), "Principales: " + caso);
        }
    }

    private static MockHttpServletRequestBuilder pedido(String[] c) {
        MockHttpServletRequestBuilder pedido = c[0].isEmpty()
                ? get("/api/v1/red").param("localidad", c[2])
                : get("/api/v1/instituciones/{id}/red", Numeros.id(c[0])).param("alcance", c[1].equals("5") ? "radio" : "localidad");
        if (!c[3].isEmpty()) {
            pedido.param("recursero", c[3]);
        }
        if (!c[4].isEmpty()) {
            pedido.param("necesidad", Necesidad.desdeEtiqueta(c[4]).name());
        }
        return pedido;
    }

    private static Map<String, String> esperado(String columna) {
        Map<String, String> metrosPorId = new TreeMap<>();
        Arrays.stream(columna.split(";")).filter(t -> !t.isEmpty()).map(t -> t.split("=", -1))
                .forEach(p -> metrosPorId.put(p[0], p[1]));
        return metrosPorId;
    }

    private static Map<String, String> obtenido(JsonNode efectores) {
        Map<String, String> metrosPorId = new TreeMap<>();
        for (JsonNode e : efectores) {
            JsonNode metros = e.get("distanciaMetros");
            metrosPorId.put(Numeros.de(e.at("/institucion/id").asString()), metros.isNull() ? "" : metros.asString());
        }
        return metrosPorId;
    }
}
