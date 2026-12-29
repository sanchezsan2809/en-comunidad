package ar.encomunidad.directorio.archivo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.EnComunidadApplication;
import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.red.Coordenada;
import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Localidad;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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
                 "servicioEsencial": null, "necesidades": ["Salud"], "recurseros": {"derqui": ["Sur"]}, "revisada": "2026-11-24",
                 "fuentes": [{"nombre": "Fuente pública", "enlace": "https://example.com/a", "fecha": null}],
                 "datos": [
                   {"campo": "TELEFONO", "valor": "0230-400-0000", "aclaracion": "Solo de mañana",
                    "fuente": {"nombre": "Zona Derqui", "enlace": null, "fecha": "2024"},
                    "vigencia": {"estado": "CONFIRMADO", "desde": "2026-12-01"}},
                   {"campo": "CORREO", "valor": "sede@example.com", "aclaracion": null, "fuente": null,
                    "vigencia": {"estado": "POR_CONFIRMAR", "desde": null}}]},
                {"id": "b", "nombre": "Sede B (ficticia)", "alias": [], "localidad": "Sur", "tipo": "Clubes de barrio",
                 "direccion": null, "latitud": null, "longitud": null, "precision": null, "gestion": null,
                 "servicioEsencial": null, "necesidades": [], "recurseros": {},
                 "revisada": null, "fuentes": [], "datos": []}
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
            "\"tipo\": \"Salud\"        | \"tipo\": \" \"            | a | tipo              | falta",
            "2026-11-24                 | 24/11/2026                 | a | revisada          | no es un año ni una fecha",
            "2026-11-24                 | 2026-02-30                 | a | revisada          | no es un año ni una fecha",
            "https://example.com/a      | javascript:alert(1)        | a | fuentes[0].enlace | http",
            "https://example.com/a      | https://                   | a | fuentes[0].enlace | http",
            "\"Fuente pública\"         | \"\"                       | a | fuentes[0].nombre | falta",
            "\"TELEFONO\"               | \"CELULAR\"                | a | datos[0].campo    | valor desconocido",
            "\"0230-400-0000\"          | \"\"                       | a | datos[0].valor    | falta",
            "\"fecha\": \"2024\"        | \"fecha\": \"hace poco\"    | a | datos[0].fuente.fecha    | no es un año",
            "\"CONFIRMADO\"             | \"VIGENTE\"                | a | datos[0].vigencia.estado | valor desconocido",
            "{\"estado\": \"POR_CONFIRMAR\", \"desde\": null} | null | a | datos[1].vigencia.estado | falta",
            "2026-12-01                 | ayer                       | a | datos[0].vigencia.desde  | no es un año",
            "\"datos\": []              | \"datos\": null            | b | datos             | falta"})
    @DisplayName("Un dato inválido se rechaza e informa el id y el campo")
    void datoInvalido(String original, String cambiado, String id, String campo, String detalle) throws IOException {
        List<String> problemas = problemas(VALIDO.replace(original, cambiado));
        assertEquals(1, problemas.size(), problemas.toString());
        assertTrue(problemas.getFirst().startsWith("institución " + id + ", campo " + campo + ": "), problemas.toString());
        assertTrue(problemas.getFirst().contains(detalle), problemas.toString());
    }

    @Test
    @DisplayName("Cada dato conserva su fuente, su fecha y su vigencia, y lo que falta queda vacío")
    void datosConFuente() throws IOException {
        Ficha ficha = DirectorioEnArchivo.leer(guardar(VALIDO)).porId("a").orElseThrow();
        assertEquals(Optional.of(new Fecha("2026-11-24")), ficha.revisada());
        assertEquals(List.of(new Fuente("Fuente pública", Optional.of(URI.create("https://example.com/a")), Optional.empty())),
                ficha.fuentes());
        List<Dato> datos = ficha.datos();
        assertEquals(List.of(
                new Dato(datos.getFirst().id(), Campo.TELEFONO, "0230-400-0000",
                        Optional.of(new Fuente("Zona Derqui", Optional.empty(), Optional.of(new Fecha("2024")))),
                        new Vigencia(Vigencia.Estado.CONFIRMADO, Optional.of(new Fecha("2026-12-01"))),
                        Optional.of("Solo de mañana")),
                new Dato(datos.getLast().id(), Campo.CORREO, "sede@example.com", Optional.empty(),
                        new Vigencia(Vigencia.Estado.POR_CONFIRMAR, Optional.empty()), Optional.empty())),
                datos);
    }

    @ParameterizedTest
    @CsvSource({"Desarrollo social, desarrollo-social", "Niñez, ninez", "Niñez (0 a 3) y  familia, ninez-0-a-3-y-familia"})
    @DisplayName("El servicio esencial pasa a ser una función siempre visible, con un código derivado del nombre")
    void funciones(String nombre, String codigo) throws IOException {
        DirectorioEnArchivo directorio = DirectorioEnArchivo.leer(guardar(conServicios(nombre, nombre)));
        Set<Funcion> esperadas = Set.of(new Funcion(codigo, nombre, true));
        assertEquals(esperadas, directorio.porId("a").orElseThrow().institucion().funciones());
        assertEquals(esperadas, directorio.porId("b").orElseThrow().institucion().funciones());
        assertTrue(DirectorioEnArchivo.leer(guardar(VALIDO)).porId("a").orElseThrow().institucion().funciones().isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"Niñez, NIÑEZ, se escribe distinto", "Niñez, ¿?, no tiene letras ni números"})
    @DisplayName("Dos servicios que darían el mismo código no se unen solos: se informa cuál corregir, sin citarlo")
    void servicioAmbiguo(String deA, String deB, String detalle) throws IOException {
        List<String> problemas = problemas(conServicios(deA, deB));
        assertEquals(1, problemas.size(), problemas.toString());
        assertTrue(problemas.getFirst().startsWith("institución b, campo servicioEsencial: " + detalle), problemas.toString());
        assertFalse(problemas.toString().contains(deB), problemas.toString());
    }

    @Test
    @DisplayName("Un archivo anterior, sin datos con fuente, se rechaza con un solo aviso")
    void versionAnterior() throws IOException {
        List<String> problemas = problemas(VALIDO.replaceAll("(?s)\"datos\": \\[.*?\\]}", "\"datos\": null}"));
        assertEquals(1, problemas.size(), problemas.toString());
        assertTrue(problemas.getFirst().contains("volver a exportarlo"), problemas.toString());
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

    private static String conServicios(String deA, String deB) {
        String vacio = "\"servicioEsencial\": null";
        return VALIDO.replaceFirst(vacio, "\"servicioEsencial\": \"" + deA + "\"")
                .replace(vacio, "\"servicioEsencial\": \"" + deB + "\"");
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
