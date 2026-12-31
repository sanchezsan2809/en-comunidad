package ar.encomunidad.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** El contrato que usa la web para generar sus tipos (npm run api:tipos). */
@PruebaHttp
class ContratoTest {

    private static final Path DESTINO = Path.of("target/openapi.json");

    @Autowired
    private MockMvc mvc;

    @Test
    @DisplayName("Escribe target/openapi.json, con las claves ordenadas para poder compararlo")
    void escribirContrato() throws Exception {
        JsonMapper ordenado = JsonMapper.builder()
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, SerializationFeature.INDENT_OUTPUT)
                .build();
        Files.writeString(DESTINO, ordenado.writeValueAsString(ordenado.readValue(leer(), Map.class)) + "\n");
        assertTrue(Files.size(DESTINO) > 0);
    }

    @Test
    @DisplayName("El contrato marca como anulables los campos que pueden venir en null, y solo esos")
    void camposAnulables() throws Exception {
        JsonNode esquemas = JsonMapper.shared().readTree(leer()).at("/components/schemas");
        assertEquals(Set.of("direccion", "gestion", "punto"), anulables(esquemas.get("Institucion")));
        assertEquals(Set.of(), anulables(esquemas.get("Funcion")));
        assertEquals(Set.of("precision"), anulables(esquemas.get("Punto")));
        assertEquals(Set.of("origen"), anulables(esquemas.get("Red")));
        assertEquals(Set.of("localidad", "radioKm"), anulables(esquemas.get("Alcance")));
        assertEquals(Set.of("distanciaMetros"), anulables(esquemas.get("Efector")));
        assertEquals(Set.of("anio"), anulables(esquemas.get("Recursero")));
        assertEquals(Set.of("geometry"), anulables(esquemas.get("Localidad")));
        assertEquals(Set.of("revisada"), anulables(esquemas.get("Ficha")));
        assertEquals(Set.of(), anulables(esquemas.get("GrupoDeDatos")));
        assertEquals(Set.of("fuente", "aclaracion"), anulables(esquemas.get("Dato")));
        assertEquals(Set.of("fuente"), anulables(esquemas.get("Cobertura")));
        assertEquals(Set.of("enlace", "fecha"), anulables(esquemas.get("Fuente")));
        assertEquals(Set.of("desde"), anulables(esquemas.get("Vigencia")));
        assertEquals(Set.of("aclaracion"), anulables(esquemas.get("Situacion")));
        assertEquals(Set.of("validadoPor", "validado"), anulables(esquemas.get("Recorrido")));
        assertEquals(Set.of("resolucion"), anulables(esquemas.get("Paso")));
        assertEquals(Set.of("edad", "gestion", "conEquipoDeOrientacion"), anulables(esquemas.get("Condicion")));
        assertEquals(Set.of(), anulables(esquemas.get("Resolucion")));
        assertEquals(10, esquemas.at("/Institucion/required").size());
    }

    private String leer() throws Exception {
        return mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static Set<String> anulables(JsonNode esquema) {
        Set<String> campos = new HashSet<>();
        esquema.get("properties").properties().forEach(p -> {
            JsonNode tipo = p.getValue();
            if (tipo.toString().contains("\"null\"")) {
                campos.add(p.getKey());
            }
        });
        return campos;
    }
}
