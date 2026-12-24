package ar.encomunidad.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@PruebaHttp
class ApiDeLecturaTest {

    private static final List<String> CONTACTOS = List.of("telefono", "correo", "email", "contacto", "horario");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper json;

    @ParameterizedTest
    @CsvSource({
            "niñez, 0",
            "NINEZ, 0",
            "biblioteca popular, 10",
            "salita las acacias, 9",
            "SECUNDARIA DEL CEIBAL, 6",
            "emergencias, ''",
            "desarrollo social, 1",
            "recreacion, 7"})
    @DisplayName("La búsqueda ignora mayúsculas y tildes, y mira nombre, alias, necesidades y servicio esencial")
    void busqueda(String q, String id) throws Exception {
        JsonNode r = leer("/api/v1/instituciones?q={q}", q);
        assertEquals(id.isEmpty() ? List.of() : List.of(id), ids(r));
        assertEquals(id.isEmpty() ? 0 : 1, r.get("total").asInt());
    }

    @Test
    @DisplayName("Sin filtros devuelve todo el directorio, ordenado por nombre")
    void todasOrdenadas() throws Exception {
        assertEquals(List.of("10", "4", "5", "9", "7", "1", "6", "11", "2", "8", "3", "0", "12"),
                ids(leer("/api/v1/instituciones")));
    }

    @Test
    @DisplayName("Los filtros del listado se combinan")
    void filtrosDelListado() throws Exception {
        assertEquals(List.of("8", "12"), ids(leer("/api/v1/instituciones?conPunto=false")));
        assertEquals(11, leer("/api/v1/instituciones?conPunto=true").get("total").asInt());
        assertEquals(List.of("9"), ids(leer("/api/v1/instituciones?localidad=Sur&tipo=Salud&necesidad=SALUD")));
    }

    @Test
    @DisplayName("Con recursero, el listado suma la sede externa que ese recursero asigna a la localidad")
    void sedeExternaEnElListado() throws Exception {
        assertEquals(List.of("9", "11"), ids(leer("/api/v1/instituciones?localidad=Sur&recursero=derqui")));
    }

    @Test
    @DisplayName("Los datos que faltan van como null, no se omiten")
    void camposSinDato() throws Exception {
        JsonNode sede = leer("/api/v1/instituciones/8");
        assertEquals(Set.of("id", "nombre", "alias", "localidad", "tipo", "direccion", "gestion", "punto",
                "servicioEsencial", "necesidades"), Set.copyOf(sede.propertyNames()));
        assertTrue(sede.get("punto").isNull());
        assertTrue(sede.get("servicioEsencial").isNull());
        // Tiene punto, pero la fuente no informa su precisión.
        assertTrue(leer("/api/v1/instituciones/10").at("/punto/precision").isNull());
    }

    @ParameterizedTest
    @CsvSource({"3, sin informar", "2, pending", "7, club de barrio"})
    @DisplayName("RF-10: la gestión queda en null si la fuente no la informa")
    void gestionSinDeducir(String id, String motivo) throws Exception {
        assertTrue(leer("/api/v1/instituciones/{id}", id).get("gestion").isNull(), motivo);
    }

    @Test
    @DisplayName("La distancia es aproximada si uno de los puntos es una referencia, y null si falta uno")
    void distancias() throws Exception {
        mvc.perform(get("/api/v1/instituciones/6/red"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alcance.tipo").value("localidad"))
                .andExpect(jsonPath("$.alcance.localidad").value("Norte"))
                .andExpect(jsonPath("$.alcance.radioKm").value(nullValue()))
                .andExpect(jsonPath("$.efectores[0].institucion.id").value("7"))
                .andExpect(jsonPath("$.efectores[0].distanciaMetros").value(849))
                .andExpect(jsonPath("$.efectores[0].distanciaAproximada").value(true))
                .andExpect(jsonPath("$.efectores[1].institucion.id").value("8"))
                .andExpect(jsonPath("$.efectores[1].distanciaMetros").value(nullValue()))
                .andExpect(jsonPath("$.efectores[1].distanciaAproximada").value(false))
                .andExpect(jsonPath("$.redEsencial.principales[0].distanciaAproximada").value(false));
        // Desde una referencia, todas las distancias medidas son aproximadas.
        mvc.perform(get("/api/v1/instituciones/7/red?alcance=radio"))
                .andExpect(jsonPath("$.alcance.radioKm").value(5))
                .andExpect(jsonPath("$.redEsencial.principales[0].distanciaAproximada").value(true));
    }

    @Test
    @DisplayName("RF-07: los filtros cambian los efectores, no la red esencial")
    void filtrosSoloEnEfectores() throws Exception {
        mvc.perform(get("/api/v1/instituciones/6/red").param("tipo", "Comedores y merenderos"))
                .andExpect(jsonPath("$.efectores[*].institucion.id", contains("8")))
                .andExpect(jsonPath("$.redEsencial.principales", hasSize(3)))
                .andExpect(jsonPath("$.redEsencial.otrasSedes", hasSize(1)));
    }

    @Test
    @DisplayName("Sin localidad, la red es la de todo el partido, sin origen ni distancias")
    void todoElPartido() throws Exception {
        mvc.perform(get("/api/v1/red"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origen").value(nullValue()))
                .andExpect(jsonPath("$.alcance.tipo").value("partido"))
                .andExpect(jsonPath("$.efectores", hasSize(9)))
                .andExpect(jsonPath("$.efectores[0].distanciaMetros").value(nullValue()));
    }

    @Test
    @DisplayName("Los catálogos traen lo necesario para armar los filtros")
    void catalogos() throws Exception {
        mvc.perform(get("/api/v1/catalogos"))
                .andExpect(jsonPath("$.localidades", contains("Centro", "Norte", "Sur")))
                .andExpect(jsonPath("$.tipos", hasSize(9)))
                .andExpect(jsonPath("$.necesidades", hasSize(8)))
                .andExpect(jsonPath("$.necesidades[2].codigo").value("SALUD"))
                .andExpect(jsonPath("$.necesidades[2].nombre").value("Salud"))
                .andExpect(jsonPath("$.recurseros[*].clave", contains("delviso", "villarosa", "derqui")))
                .andExpect(jsonPath("$.recurseros[2].anio").value(nullValue()))
                .andExpect(jsonPath("$.serviciosEsenciales", contains("Cultura", "Desarrollo social", "Niñez")));
    }

    @Test
    @DisplayName("Los perímetros salen como GeoJSON, con la longitud antes que la latitud")
    void localidades() throws Exception {
        mvc.perform(get("/api/v1/localidades"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("FeatureCollection"))
                .andExpect(jsonPath("$.features[*].properties.nombre", contains("Centro", "Norte", "Sur")))
                .andExpect(jsonPath("$.features[0].type").value("Feature"))
                .andExpect(jsonPath("$.features[0].geometry.type").value("MultiPolygon"))
                .andExpect(jsonPath("$.features[0].geometry.coordinates[0][0]", hasSize(5)))
                .andExpect(jsonPath("$.features[0].geometry.coordinates[0][0][0]", contains(-58.93, -34.485)));
    }

    @Test
    @DisplayName("Ninguna respuesta tiene un campo de contacto")
    void sinContactos() throws Exception {
        List<String> rutas = new ArrayList<>(List.of("/api/v1/instituciones", "/api/v1/red", "/api/v1/catalogos",
                "/api/v1/localidades"));
        for (String id : ids(leer("/api/v1/instituciones"))) {
            rutas.add("/api/v1/instituciones/" + id);
            rutas.add("/api/v1/instituciones/" + id + "/red");
        }
        rutas.add("/api/v1/instituciones/6/red?alcance=radio");
        for (String ruta : rutas) {
            sinContactos(leer(ruta), ruta);
        }
    }

    @Test
    @DisplayName("OpenAPI describe los seis endpoints y ninguno más")
    void openApi() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths.keys()", containsInAnyOrder("/api/v1/instituciones",
                        "/api/v1/instituciones/{id}", "/api/v1/instituciones/{id}/red", "/api/v1/red",
                        "/api/v1/catalogos", "/api/v1/localidades")));
    }

    @Test
    @DisplayName("Actuator expone solo health")
    void soloHealth() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/info")).andExpect(status().isNotFound());
    }

    private void sinContactos(JsonNode nodo, String ruta) {
        for (String campo : nodo.propertyNames()) {
            String nombre = campo.toLowerCase(Locale.ROOT);
            assertTrue(CONTACTOS.stream().noneMatch(nombre::contains), ruta + " expone el campo " + campo);
        }
        nodo.forEach(hijo -> sinContactos(hijo, ruta));
    }

    private JsonNode leer(String ruta, Object... variables) throws Exception {
        return json.readTree(mvc.perform(get(ruta, variables)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private static List<String> ids(JsonNode listado) {
        List<String> ids = new ArrayList<>();
        listado.get("instituciones").forEach(i -> ids.add(i.get("id").asString()));
        return ids;
    }
}
