package ar.encomunidad.directorio.archivo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.EnComunidadApplication;
import ar.encomunidad.red.Coordenada;
import ar.encomunidad.red.Localidad;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

class DirectorioEnArchivoTest {

    private static final String VALIDO = """
            {
              "localidades": ["Norte", "Sur"],
              "recurseros": [{"clave": "derqui", "nombre": "Zona Derqui", "anio": null}],
              "instituciones": [
                {"id": "a", "nombre": "Sede A (ficticia)", "alias": [], "localidad": "Norte", "tipo": "Salud",
                 "direccion": null, "latitud": -34.4, "longitud": -58.8, "precision": "FUENTE", "gestion": "ESTATAL",
                 "servicioEsencial": null, "necesidades": ["Salud"], "recurseros": {"derqui": ["Sur"]}},
                {"id": "b", "nombre": "Sede B (ficticia)", "alias": [], "localidad": "Sur", "tipo": "Clubes de barrio",
                 "direccion": null, "latitud": null, "longitud": null, "precision": null, "gestion": null,
                 "servicioEsencial": null, "necesidades": [], "recurseros": {}}
              ]
            }
            """;

    @TempDir
    private Path carpeta;

    @Test
    @DisplayName("Lee un archivo válido")
    void valido() throws IOException {
        DirectorioEnArchivo directorio = DirectorioEnArchivo.leer(guardar(VALIDO));
        assertEquals(2, directorio.fichas().size());
        assertTrue(directorio.porId("a").orElseThrow().institucion().punto().isPresent());
        assertTrue(directorio.porId("b").orElseThrow().institucion().punto().isEmpty());
        assertTrue(directorio.porId("c").isEmpty());
    }

    @ParameterizedTest(name = "{2}, campo {3}: {4}")
    @CsvSource(quoteCharacter = '\'', delimiter = '|', value = {
            "\"id\": \"b\"              | \"id\": \"a\"              | a | id                | está repetido",
            "\"localidad\": \"Norte\"   | \"localidad\": \"Oeste\"   | a | localidad         | no está en la lista",
            "\"localidad\": \"Sur\"     | \"localidad\": null        | b | localidad         | falta",
            "\"derqui\": [\"Sur\"]      | \"derqui\": [\"Oeste\"]    | a | recurseros.derqui | no está en la lista",
            "\"derqui\": [\"Sur\"]      | \"otro\": [\"Sur\"]        | a | recurseros        | valor desconocido",
            "[\"Salud\"]                | [\"Vivienda\"]             | a | necesidades       | valor desconocido",
            "\"latitud\": -34.4         | \"latitud\": -134.4        | a | latitud           | fuera de rango",
            "\"longitud\": -58.8        | \"longitud\": 180.5        | a | longitud          | fuera de rango",
            "\"latitud\": -34.4         | \"latitud\": null          | a | latitud           | falta",
            "\"longitud\": -58.8        | \"longitud\": null         | a | longitud          | falta",
            "\"precision\": null        | \"precision\": \"FUENTE\"  | b | precision         | faltan las coordenadas",
            "\"precision\": \"FUENTE\"  | \"precision\": \"OTRA\"    | a | precision         | valor desconocido",
            "\"gestion\": \"ESTATAL\"   | \"gestion\": \"pending\"   | a | gestion           | valor desconocido",
            "\"nombre\": \"Sede A (ficticia)\" | \"nombre\": \"\"    | a | nombre            | falta",
            "\"tipo\": \"Salud\"        | \"tipo\": \" \"            | a | tipo              | falta"})
    @DisplayName("Un dato inválido se rechaza e informa el id y el campo")
    void datoInvalido(String original, String cambiado, String id, String campo, String detalle) throws IOException {
        List<String> problemas = problemas(VALIDO.replace(original, cambiado));
        assertEquals(1, problemas.size(), problemas.toString());
        assertTrue(problemas.getFirst().startsWith("institución " + id + ", campo " + campo + ": "), problemas.toString());
        assertTrue(problemas.getFirst().contains(detalle), problemas.toString());
    }

    @Test
    @DisplayName("Los mensajes no citan el valor inválido, que puede ser un dato personal")
    void sinValores() throws IOException {
        String mensajes = problemas(VALIDO.replace("\"localidad\": \"Sur\"", "\"localidad\": \"Persona Ficticia\"")
                .replace("\"ESTATAL\"", "\"Persona Ficticia\"")
                .replace("[\"Salud\"]", "[\"Persona Ficticia\"]")
                .replace("{\"derqui\": [\"Sur\"]}", "{\"Persona Ficticia\": [\"Sur\"]}")).toString();
        assertEquals(4, mensajes.split("campo ").length - 1, mensajes);
        assertFalse(mensajes.contains("Persona"), mensajes);
    }

    @Test
    @DisplayName("Los perímetros son opcionales: un archivo sin ellos sigue siendo válido")
    void perimetros() throws IOException {
        Localidad norte = new Localidad("Norte");
        assertTrue(DirectorioEnArchivo.leer(guardar(VALIDO)).perimetro(norte).isEmpty());

        DirectorioEnArchivo conPerimetro = DirectorioEnArchivo.leer(guardar(conPerimetro("Norte", """
                {"type": "MultiPolygon", "coordinates": [[[[-58.8, -34.4], [-58.7, -34.4], [-58.7, -34.3], [-58.8, -34.4]]]]}
                """)));
        assertEquals(new Coordenada(-34.4, -58.8),
                conPerimetro.perimetro(norte).orElseThrow().poligonos().getFirst().getFirst().getFirst());
        assertTrue(conPerimetro.perimetro(new Localidad("Sur")).isEmpty());
    }

    @ParameterizedTest(name = "{0}: {2}")
    @CsvSource(delimiter = '|', quoteCharacter = '\'', value = {
            "Oeste | {\"type\": \"Polygon\", \"coordinates\": [[[1,1],[1,2],[2,2],[1,1]]]}      | no está en la lista",
            "Norte | null                                                                     | falta el tipo",
            "Norte | {\"type\": \"Point\", \"coordinates\": [1,1]}                              | desconocido \"Point\"",
            "Norte | {\"type\": \"Polygon\", \"coordinates\": []}                               | vacía",
            "Norte | {\"type\": \"Polygon\", \"coordinates\": [[1,1],[1,2],[2,2],[1,1]]}        | forma",
            "Norte | {\"type\": \"Polygon\", \"coordinates\": [[[1,1],[1,2],[1,1]]]}            | menos de 4",
            "Norte | {\"type\": \"Polygon\", \"coordinates\": [[[1,1],[1,2],[2,2],[3,3]]]}      | no está cerrado",
            "Norte | {\"type\": \"Polygon\", \"coordinates\": [[[1,91],[1,2],[2,2],[1,91]]]}    | fuera de rango",
            "Norte | {\"type\": \"Polygon\", \"coordinates\": [[[1,\"a\"],[1,2],[2,2],[1,1]]]}  | [longitud, latitud]"})
    @DisplayName("Un perímetro de una localidad desconocida o mal formado se rechaza")
    void perimetroInvalido(String localidad, String geometria, String detalle) throws IOException {
        List<String> problemas = problemas(conPerimetro(localidad, geometria));
        assertEquals(1, problemas.size(), problemas.toString());
        assertTrue(problemas.getFirst().startsWith("perimetros, localidad \"" + localidad + "\": "), problemas.toString());
        assertTrue(problemas.getFirst().contains(detalle), problemas.toString());
    }

    @Test
    @DisplayName("Informa todos los problemas juntos, sin nombrar a las instituciones")
    void todosLosProblemas() throws IOException {
        List<String> problemas = problemas(VALIDO.replace("[\"Salud\"]", "[\"Vivienda\"]")
                .replace("\"localidad\": \"Sur\"", "\"localidad\": \"Oeste\""));
        assertEquals(2, problemas.size());
        assertFalse(problemas.toString().contains("Sede"));
    }

    @Test
    @DisplayName("Un campo que no se espera, como un teléfono, se rechaza sin mostrar su valor")
    void campoDesconocido() throws IOException {
        String mensaje = problemas(VALIDO.replace("\"id\": \"a\"", "\"telefono\": \"0000-000000\", \"id\": \"a\"")).getFirst();
        assertTrue(mensaje.contains("telefono"), mensaje);
        assertFalse(mensaje.contains("0000"), mensaje);
    }

    @Test
    @DisplayName("Un JSON roto o un archivo que no existe se informan")
    void archivoIlegible() throws IOException {
        assertTrue(problemas("{\"localidades\": [").getFirst().contains("no es un JSON válido"));
        String inexistente = carpeta.resolve("no-existe.json").toString();
        assertTrue(assertThrows(DirectorioInvalidoException.class, () -> DirectorioEnArchivo.leer(inexistente))
                .getMessage().contains("no existe"));
    }

    @Test
    @DisplayName("Con un directorio inválido la aplicación no arranca")
    void noArranca() throws IOException {
        String ruta = guardar(VALIDO.replace("\"id\": \"b\"", "\"id\": \"a\""));
        SpringApplicationBuilder aplicacion = new SpringApplicationBuilder(EnComunidadApplication.class)
                .web(WebApplicationType.NONE);
        Throwable error = assertThrows(RuntimeException.class,
                () -> aplicacion.run("--encomunidad.directorio.ruta=" + ruta));
        while (error.getCause() != null) {
            error = error.getCause();
        }
        assertEquals(DirectorioInvalidoException.class, error.getClass());
    }

    private static String conPerimetro(String localidad, String geometria) {
        return VALIDO.replaceFirst("\\{", "{\"perimetros\": {\"" + localidad + "\": " + geometria.strip() + "},");
    }

    private List<String> problemas(String contenido) throws IOException {
        String ruta = guardar(contenido);
        return assertThrows(DirectorioInvalidoException.class, () -> DirectorioEnArchivo.leer(ruta)).problemas();
    }

    private String guardar(String contenido) throws IOException {
        return Files.writeString(carpeta.resolve("directorio.json"), contenido).toString();
    }
}
