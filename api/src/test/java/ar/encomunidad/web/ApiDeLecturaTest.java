package ar.encomunidad.web;

import static ar.encomunidad.web.Numeros.id;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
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

    private static final Set<Campo> CAMPOS_DE_CONTACTO =
            Set.of(Campo.TELEFONO, Campo.CORREO, Campo.INSTAGRAM, Campo.CONTACTO);

    @Autowired
    private Directorio directorio;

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
    @DisplayName("La búsqueda ignora mayúsculas y tildes, y mira nombre, alias, necesidades y funciones")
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
        JsonNode sede = leer("/api/v1/instituciones/{id}", id("8")).get("institucion");
        assertEquals(Set.of("id", "nombre", "alias", "localidad", "tipo", "direccion", "gestion", "punto",
                "funciones", "necesidades"), Set.copyOf(sede.propertyNames()));
        assertTrue(sede.get("punto").isNull());
        assertTrue(sede.get("funciones").isEmpty());
        // Tiene punto, pero la fuente no informa su precisión.
        assertTrue(leer("/api/v1/instituciones/{id}", id("10")).at("/institucion/punto/precision").isNull());
    }

    @Test
    @DisplayName("Cada institución informa las funciones que cumple")
    void funciones() throws Exception {
        mvc.perform(get("/api/v1/instituciones/{id}", id("1")))
                .andExpect(jsonPath("$.institucion.funciones", hasSize(1)))
                .andExpect(jsonPath("$.institucion.funciones[0].codigo").value("desarrollo-social"))
                .andExpect(jsonPath("$.institucion.funciones[0].nombre").value("Desarrollo social"))
                .andExpect(jsonPath("$.institucion.funciones[0].siempreVisible").value(true))
                .andExpect(jsonPath("$.coberturas", hasSize(1)))
                .andExpect(jsonPath("$.coberturas[0].funcion.codigo").value("desarrollo-social"))
                .andExpect(jsonPath("$.coberturas[0].localidades", hasSize(0)))
                .andExpect(jsonPath("$.coberturas[0].fuente").value(nullValue()))
                .andExpect(jsonPath("$.coberturas[0].vigencia.estado").value("POR_CONFIRMAR"));
    }

    @ParameterizedTest
    @CsvSource({"3, sin informar", "2, pending", "7, club de barrio"})
    @DisplayName("RF-10: la gestión queda en null si la fuente no la informa")
    void gestionSinDeducir(String id, String motivo) throws Exception {
        assertTrue(leer("/api/v1/instituciones/{id}", id(id)).at("/institucion/gestion").isNull(), motivo);
    }

    @Test
    @DisplayName("La distancia es aproximada si uno de los puntos es una referencia, y null si falta uno")
    void distancias() throws Exception {
        mvc.perform(get("/api/v1/instituciones/{id}/red", id("6")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alcance.tipo").value("localidad"))
                .andExpect(jsonPath("$.alcance.localidad").value("Norte"))
                .andExpect(jsonPath("$.alcance.radioKm").value(nullValue()))
                .andExpect(jsonPath("$.efectores[0].institucion.id").value(id("7")))
                .andExpect(jsonPath("$.efectores[0].distanciaMetros").value(849))
                .andExpect(jsonPath("$.efectores[0].distanciaAproximada").value(true))
                .andExpect(jsonPath("$.efectores[1].institucion.id").value(id("8")))
                .andExpect(jsonPath("$.efectores[1].distanciaMetros").value(nullValue()))
                .andExpect(jsonPath("$.efectores[1].distanciaAproximada").value(false))
                .andExpect(jsonPath("$.redEsencial.principales[0].distanciaAproximada").value(false));
        // Desde una referencia, todas las distancias medidas son aproximadas.
        mvc.perform(get("/api/v1/instituciones/{id}/red?alcance=radio", id("7")))
                .andExpect(jsonPath("$.alcance.radioKm").value(5))
                .andExpect(jsonPath("$.redEsencial.principales[0].distanciaAproximada").value(true));
    }

    @Test
    @DisplayName("RF-07: los filtros cambian los efectores, no la red esencial")
    void filtrosSoloEnEfectores() throws Exception {
        mvc.perform(get("/api/v1/instituciones/{id}/red", id("6")).param("tipo", "Comedores y merenderos"))
                .andExpect(jsonPath("$.efectores[*].institucion.id", contains(id("8"))))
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
                .andExpect(jsonPath("$.funciones[*].codigo", contains("cultura", "desarrollo-social", "ninez")))
                .andExpect(jsonPath("$.funciones[*].nombre", contains("Cultura", "Desarrollo social", "Niñez")))
                // Las que no cumple nadie van aparte: no sirven para filtrar ni para mostrar.
                .andExpect(jsonPath("$.funcionesAsignables", hasSize(11)))
                .andExpect(jsonPath("$.funcionesAsignables[*].codigo", hasItem("servicio-local")));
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
    @DisplayName("Fuera de la ficha, ninguna respuesta tiene un campo ni un valor de contacto")
    void sinContactos() throws Exception {
        List<String> rutas = new ArrayList<>(List.of("/api/v1/instituciones", "/api/v1/red", "/api/v1/catalogos",
                "/api/v1/localidades", "/api/v1/instituciones/" + id("6") + "/red?alcance=radio"));
        List<String> valores = new ArrayList<>();
        for (Ficha ficha : directorio.fichas()) {
            rutas.add("/api/v1/instituciones/" + ficha.institucion().id() + "/red");
            ficha.datos().stream().filter(d -> CAMPOS_DE_CONTACTO.contains(d.campo())).map(Dato::valor).forEach(valores::add);
        }
        assertEquals(11, valores.size(), "la demostración tiene contactos para comprobar");
        for (String ruta : rutas) {
            JsonNode respuesta = leer(ruta);
            sinContactos(respuesta, ruta);
            String cuerpo = respuesta.toString();
            valores.forEach(v -> assertFalse(cuerpo.contains(v), () -> ruta + " expone un contacto"));
        }
    }

    @Test
    @DisplayName("Buscar un contacto no dice de quién es")
    void busquedaPorContacto() throws Exception {
        for (String q : List.of("0230-400-0009", "0230", "salud.lasacacias", "@example.com")) {
            assertEquals(0, leer("/api/v1/instituciones?q={q}", q).get("total").asInt());
        }
    }

    @Test
    @DisplayName("La ficha tiene solo los campos previstos y ningún dato de una persona")
    void camposDeLaFicha() throws Exception {
        for (Ficha f : directorio.fichas()) {
            JsonNode ficha = leer("/api/v1/instituciones/{id}", f.institucion().id());
            campos(ficha, "institucion", "fuentes", "revisada", "datos", "coberturas");
            ficha.get("coberturas").forEach(c -> campos(c, "funcion", "localidades", "fuente", "vigencia"));
            ficha.get("fuentes").forEach(fuente -> campos(fuente, "nombre", "enlace", "fecha"));
            int cantidad = 0;
            for (JsonNode grupo : ficha.get("datos")) {
                campos(grupo, "campo", "fuentesDifieren", "valores");
                for (JsonNode dato : grupo.get("valores")) {
                    campos(dato, "id", "valor", "fuente", "vigencia", "aclaracion");
                    campos(dato.get("vigencia"), "estado", "desde");
                    if (!dato.get("fuente").isNull()) {
                        campos(dato.get("fuente"), "nombre", "enlace", "fecha");
                    }
                    cantidad++;
                }
            }
            assertEquals(f.datos().size(), cantidad, "no se pierde ningún dato");
            String cuerpo = ficha.toString();
            assertFalse(cuerpo.contains("Persona Ficticia") || cuerpo.contains("11 0000-"), "expone un dato personal");
        }
    }

    @Test
    @DisplayName("RF-13 y RF-28: cada dato lleva su fuente, su fecha y su vigencia, y las fuentes que difieren se ven todas")
    void fichaCompleta() throws Exception {
        mvc.perform(get("/api/v1/instituciones/{id}", id("9")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.institucion.id").value(id("9")))
                .andExpect(jsonPath("$.revisada").value("2026-11-24"))
                .andExpect(jsonPath("$.fuentes[*].nombre", contains("Fuente pública", "Zona Derqui")))
                .andExpect(jsonPath("$.datos[*].campo",
                        contains("TELEFONO", "CORREO", "HORARIO", "DIRECCION", "POBLACION", "ACTIVIDADES")))
                .andExpect(jsonPath("$.datos[0].fuentesDifieren").value(false))
                .andExpect(jsonPath("$.datos[0].valores[*].vigencia.estado", contains("CONFIRMADO", "DESCARTADO")))
                .andExpect(jsonPath("$.datos[0].valores[0].vigencia.desde").value("2026-12-01"))
                .andExpect(jsonPath("$.datos[0].valores[0].fuente.enlace").value("https://example.com/salita"))
                .andExpect(jsonPath("$.datos[0].valores[1].vigencia.desde").value(nullValue()))
                .andExpect(jsonPath("$.datos[2].fuentesDifieren").value(true))
                .andExpect(jsonPath("$.datos[2].valores", hasSize(2)))
                .andExpect(jsonPath("$.datos[2].valores[1].fuente.fecha").value(nullValue()))
                .andExpect(jsonPath("$.datos[3].fuentesDifieren").value(true))
                .andExpect(jsonPath("$.datos[4].valores[0].fuente").value(nullValue()));
        // «2024» sigue siendo un año.
        assertEquals("2024", leer("/api/v1/instituciones/{id}", id("12")).at("/datos/0/valores/0/fuente/fecha").asString());
        assertTrue(leer("/api/v1/instituciones/{id}", id("10")).get("datos").isEmpty());
    }

    @Test
    @DisplayName("RF-19: el relevamiento cuenta las fichas por necesidad, también las que dan cero")
    void conteos() throws Exception {
        JsonNode todo = leer("/api/v1/relevamiento");
        assertTrue(todo.get("localidad").isNull());
        assertEquals(13, todo.get("fichas").asInt());
        assertEquals(2, todo.get("sinCoordenadas").asInt());
        // En el orden de Necesidad, que es el del MVP.
        assertEquals(List.of(2, 2, 2, 4, 3, 1, 1, 0), conteos(todo));
        JsonNode norte = leer("/api/v1/relevamiento?localidad=Norte");
        assertEquals("Norte", norte.get("localidad").asString());
        assertEquals(4, norte.get("fichas").asInt());
        assertEquals(1, norte.get("sinCoordenadas").asInt());
        assertEquals(List.of(1, 1, 0, 0, 1, 1, 0, 0), conteos(norte));
    }

    @Test
    @DisplayName("RF-37: el relevamiento dice qué funciones faltan en cada localidad, sin contactos")
    void funcionesSinCubrir() throws Exception {
        mvc.perform(get("/api/v1/relevamiento"))
                .andExpect(jsonPath("$.funciones", hasSize(11)))
                // El archivo no informa territorios.
                .andExpect(jsonPath("$.funciones[?(@.funcion.codigo == 'cultura')].estados[*].localidad", contains("Centro", "Norte", "Sur")))
                .andExpect(jsonPath("$.funciones[?(@.funcion.codigo == 'cultura')].estados[*].estado",
                        contains("SIN_TERRITORIO", "SIN_TERRITORIO", "SIN_TERRITORIO")))
                .andExpect(jsonPath("$.funciones[?(@.funcion.codigo == 'cultura')].instituciones[*].id", contains(id("4"), id("5"))))
                .andExpect(jsonPath("$.funciones[?(@.distrital == true)].funcion.codigo", contains("defensoria-del-pueblo",
                        "inspeccion-de-nivel-o-modalidad", "inspeccion-de-psicologia-comunitaria-y-pedagogia-social",
                        "jefatura-distrital-de-educacion", "mediacion")))
                .andExpect(jsonPath("$.funciones[?(@.funcion.codigo == 'mediacion')].estados[*].estado", contains("SIN_CARGAR")));
        String cuerpo = leer("/api/v1/relevamiento").toString().toLowerCase(Locale.ROOT);
        CONTACTOS.forEach(c -> assertFalse(cuerpo.contains(c), c));
    }

    private static List<Integer> conteos(JsonNode relevamiento) {
        List<Integer> conteos = new ArrayList<>();
        relevamiento.get("necesidades").forEach(n -> conteos.add(n.get("fichas").asInt()));
        return conteos;
    }

    @Test
    @DisplayName("OpenAPI describe estos endpoints y ninguno más")
    void openApi() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths.keys()", containsInAnyOrder("/api/v1/instituciones",
                        "/api/v1/instituciones/{id}", "/api/v1/instituciones/{id}/red", "/api/v1/red",
                        "/api/v1/catalogos", "/api/v1/localidades", "/api/v1/relevamiento",
                        "/api/v1/recorridos/situaciones", "/api/v1/recorridos/consulta",
                        "/api/v1/recorridos/versiones", "/api/v1/recorridos/versiones/{id}",
                        "/api/v1/recorridos/versiones/{id}/publicacion", "/api/v1/recorridos/versiones/{id}/retiro",
                        "/api/v1/recorridos/versiones/{id}/diferencias",
                        "/api/v1/propuestas", "/api/v1/propuestas/mias", "/api/v1/propuestas/{id}",
                        "/api/v1/propuestas/{id}/respuesta", "/api/v1/propuestas/{id}/aprobacion",
                        "/api/v1/propuestas/{id}/rechazo", "/api/v1/propuestas/{id}/pedido-de-datos",
                        "/api/v1/instituciones/{id}/acuerdos", "/api/v1/acuerdos", "/api/v1/acuerdos/{id}/versiones",
                        "/api/v1/acuerdos/{id}/versiones/{version}/conformidad", "/api/v1/acuerdos/{id}/versiones/{version}/rechazo",
                        "/api/v1/acuerdos/{id}/partes/{institucion}", "/api/v1/acuerdos/{id}/baja", "/api/v1/acuerdos/{id}/borrado",
                        "/api/v1/acuerdos/{id}/historial",
                        "/api/v1/instituciones/{id}/historial", "/api/v1/sesion", "/api/v1/sesion/clave", "/api/v1/usuarios", "/api/v1/usuarios/{id}")));
    }

    @Test
    @DisplayName("De Actuator, solo health está abierto")
    void soloHealth() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/info")).andExpect(status().isUnauthorized());
    }

    private static void campos(JsonNode nodo, String... esperados) {
        assertEquals(Set.of(esperados), Set.copyOf(nodo.propertyNames()));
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

    /** Los números del MVP de cada institución: los identificadores no se leen. */
    private static List<String> ids(JsonNode listado) {
        List<String> ids = new ArrayList<>();
        listado.get("instituciones").forEach(i -> ids.add(Numeros.de(i.get("id").asString())));
        return ids;
    }
}
