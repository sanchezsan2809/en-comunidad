package ar.encomunidad.directorio.postgres;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.BaseDePrueba;
import ar.encomunidad.BaseDePrueba.Conexion;
import ar.encomunidad.EnComunidadApplication;
import ar.encomunidad.directorio.Atencion;
import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Sede;
import ar.encomunidad.directorio.archivo.DirectorioEnArchivo;
import ar.encomunidad.directorio.archivo.DirectorioInvalidoException;
import ar.encomunidad.red.Institucion;
import jakarta.persistence.EntityManagerFactory;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Levanta la aplicación completa sobre una base vacía en cada caso. */
class CargaInicialTest {

    private static final String DEMO = "classpath:directorio-demo.json";
    private static final UUID CUALQUIERA = new UUID(0, 0);

    private final Conexion conexion = BaseDePrueba.nueva();

    @TempDir
    private Path carpeta;

    @Test
    @DisplayName("La base devuelve lo mismo que el archivo, incluido un recursero sin localidades asignadas")
    void sinPerderNada() throws IOException {
        ObjectNode demo = demo();
        ((ObjectNode) demo.get("instituciones").get(3).get("recurseros")).putArray("villarosa");
        String ruta = guardar(demo);
        Directorio archivo = DirectorioEnArchivo.leer(ruta);
        try (ConfigurableApplicationContext api = levantar(ruta)) {
            Directorio base = api.getBean(Directorio.class);
            Set<Ficha> esperadas = archivo.fichas().stream()
                    .map(f -> comparable(f, NumeroDelMvp.aIdentificador(f.institucion().id()).toString()))
                    .collect(Collectors.toSet());
            assertEquals(esperadas, base.fichas().stream().map(f -> comparable(f, f.institucion().id()))
                    .collect(Collectors.toSet()));
            for (Ficha f : base.fichas()) {
                assertEquals(f, base.porId(f.institucion().id()).orElseThrow(), "de a una es igual que todas juntas");
            }
            assertEquals(Set.of(), base.porId(NumeroDelMvp.aIdentificador("3").toString()).orElseThrow()
                    .institucion().recurseros().get("villarosa"));
            assertEquals(archivo.recurseros(), base.recurseros());
            assertEquals(new HashSet<>(archivo.localidades()), new HashSet<>(base.localidades()));
            archivo.localidades().forEach(l -> assertEquals(archivo.perimetro(l), base.perimetro(l)));
        }
    }

    @Test
    @DisplayName("Si la base ya tiene datos, no la pisa y lo informa")
    @ExtendWith(OutputCaptureExtension.class)
    void noPisa(CapturedOutput salida) throws Exception {
        levantar(DEMO).close();
        try (Connection c = conexion.abrir()) {
            c.createStatement().execute("update institucion set nombre = 'Cambiada' where numero_mvp = '7'");
        }
        // Ni siquiera lee el archivo: este no existe.
        try (ConfigurableApplicationContext api = levantar(carpeta.resolve("no-existe.json").toString())) {
            assertEquals("Cambiada", api.getBean(Directorio.class)
                    .porId(NumeroDelMvp.aIdentificador("7").toString()).orElseThrow().institucion().nombre());
        }
        assertTrue(salida.getOut().contains("La base ya tiene 13 instituciones"));
    }

    @Test
    @DisplayName("Con un archivo inválido la aplicación no arranca y la base queda vacía")
    void archivoInvalido() throws Exception {
        ObjectNode demo = demo();
        ((ObjectNode) demo.get("instituciones").get(12)).put("localidad", "Oeste");
        assertEquals(DirectorioInvalidoException.class, causaAlLevantar(guardar(demo)).getClass());
        assertEquals(0, contar("institucion") + contar("localidad"));
    }

    @Test
    @DisplayName("Si la base rechaza una ficha, no queda ninguna de las anteriores")
    void todoONada() throws Exception {
        ObjectNode demo = demo();
        // El lector lo acepta y la base no: un byte nulo no se puede guardar.
        ((ObjectNode) demo.get("instituciones").get(12)).put("nombre", "Sede\0 (ficticia)");
        causaAlLevantar(guardar(demo));
        assertEquals(0, contar("institucion") + contar("localidad") + contar("dato"));
        levantar(DEMO).close();
        assertEquals(13, contar("institucion"));
    }

    @Test
    @DisplayName("El identificador sale siempre igual del número del MVP: cambiarlo rompería los enlaces y «Mi red»")
    void identificadorEstable() throws Exception {
        assertEquals("33842f62-58e1-372b-8cef-b1f9d081f9af", NumeroDelMvp.aIdentificador("7").toString());
        levantar(DEMO).close();
        try (Connection c = conexion.abrir();
                ResultSet r = c.createStatement().executeQuery("select id from institucion where numero_mvp = '7'")) {
            assertTrue(r.next());
            assertEquals(NumeroDelMvp.aIdentificador("7"), r.getObject(1));
        }
    }

    @Test
    @DisplayName("Las coberturas se cargan por confirmar y sin inventarles un territorio ni una fuente")
    void coberturas() throws Exception {
        levantar(DEMO).close();
        assertEquals(4, contar("cobertura"));
        assertEquals(4, contar("cobertura where vigencia = 'POR_CONFIRMAR' and vigencia_desde is null and fuente is null"));
        assertEquals(0, contar("cobertura_localidad"));
        assertEquals(13, contar("sede"), "una por ficha, aunque compartan el domicilio");
    }

    @Test
    @DisplayName("Una función del archivo que ya estaba sembrada se reutiliza, y si es siempre visible lo decide el archivo")
    void funcionSembrada() throws Exception {
        ObjectNode demo = demo();
        // Uno escrito igual y otro con el mismo código y distinta mayúscula.
        ((ObjectNode) demo.get("instituciones").get(2)).put("servicioEsencial", "Servicio Local");
        ((ObjectNode) demo.get("instituciones").get(3)).put("servicioEsencial", "Salud Mental y Consumos");
        ((ObjectNode) demo.get("instituciones").get(6)).put("servicioEsencial", "Mediación");
        try (ConfigurableApplicationContext api = levantar(guardar(demo))) {
            assertEquals(1, contar("funcion where codigo = 'servicio-local' and siempre_visible and respaldo = 'servicio-zonal'"));
            assertEquals(1, contar("funcion where nombre = 'Salud mental y consumos' and siempre_visible"));
            assertEquals(5, contar("funcion where not siempre_visible"));
            // El archivo no dice si es distrital: se conserva lo que sembró la migración.
            assertEquals(1, contar("funcion where nombre = 'Mediación' and siempre_visible and distrital"));
            assertEquals(5, contar("funcion where distrital"));
            assertTrue(api.getBean(Directorio.class).porId(NumeroDelMvp.aIdentificador("2").toString()).orElseThrow()
                    .institucion().esEsencial());
        }
    }

    @Test
    @DisplayName("Las funciones sembradas tienen el código que les daría el archivo: si no, chocarían por el nombre")
    void codigosDeLasSembradas() throws Exception {
        Map<String, String> sembradas = new LinkedHashMap<>();
        levantar(DEMO).close();
        try (Connection c = conexion.abrir();
                ResultSet r = c.createStatement().executeQuery("select codigo, nombre from funcion where not siempre_visible")) {
            while (r.next()) {
                sembradas.put(r.getString(2), r.getString(1));
            }
        }
        assertEquals(8, sembradas.size());
        ObjectNode demo = demo();
        for (Map.Entry<String, String> f : sembradas.entrySet()) {
            ((ObjectNode) demo.get("instituciones").get(2)).put("servicioEsencial", f.getKey());
            assertEquals(f.getValue(), DirectorioEnArchivo.leer(guardar(demo)).porId("2").orElseThrow().institucion()
                    .funciones().iterator().next().codigo());
        }
    }

    @Test
    @DisplayName("Una función con la cobertura descartada deja de contar para la red esencial")
    void coberturaDescartada() throws Exception {
        try (ConfigurableApplicationContext api = levantar(DEMO); Connection c = conexion.abrir()) {
            c.createStatement().execute("update cobertura set vigencia = 'DESCARTADO' where funcion = 'ninez'");
            Institucion ninez = api.getBean(Directorio.class).porId(NumeroDelMvp.aIdentificador("0").toString())
                    .orElseThrow().institucion();
            assertEquals(Set.of(), ninez.funciones());
        }
    }

    @Test
    @DisplayName("Cada ruta hace la misma cantidad de consultas con 13 fichas que con 260")
    void consultasFijas() throws Exception {
        ObjectNode grande = demo();
        ArrayNode instituciones = (ArrayNode) grande.get("instituciones");
        List<ObjectNode> originales = instituciones.valueStream().map(ObjectNode.class::cast).toList();
        for (int copia = 1; copia < 20; copia++) {
            for (ObjectNode i : originales) {
                instituciones.add(i.deepCopy().put("id", String.valueOf(copia * 100 + i.get("id").asInt())));
            }
        }
        Map<String, Long> pocas = consultasPorRuta(DEMO, conexion);
        Map<String, Long> muchas = consultasPorRuta(guardar(grande), BaseDePrueba.nueva());
        assertEquals(pocas, muchas);
        assertTrue(pocas.values().stream().allMatch(n -> n > 0 && n < 50), pocas.toString());
    }

    private Map<String, Long> consultasPorRuta(String ruta, Conexion base) throws Exception {
        String id = NumeroDelMvp.aIdentificador("6").toString();
        Map<String, Long> consultas = new LinkedHashMap<>();
        try (ConfigurableApplicationContext api = new SpringApplicationBuilder(EnComunidadApplication.class)
                        .run(base.argumentos("--encomunidad.directorio.ruta=" + ruta, "--server.port=0",
                                "--spring.jpa.properties.hibernate.generate_statistics=true",
                                "--logging.level.org.hibernate.session.metrics=off"));
                HttpClient cliente = HttpClient.newHttpClient()) {
            Statistics cuenta = api.getBean(EntityManagerFactory.class).unwrap(SessionFactory.class).getStatistics();
            String raiz = "http://localhost:" + api.getEnvironment().getProperty("local.server.port") + "/api/v1/";
            for (String r : List.of("instituciones", "instituciones/" + id, "instituciones/" + id + "/red",
                    "instituciones/" + id + "/red?alcance=radio", "red", "red?localidad=Sur&recursero=derqui&tipo=Salud",
                    "catalogos", "localidades")) {
                cuenta.clear();
                assertEquals(200, cliente.send(HttpRequest.newBuilder(URI.create(raiz + r)).build(),
                        BodyHandlers.discarding()).statusCode(), r);
                consultas.put(r, cuenta.getPrepareStatementCount());
            }
        }
        return consultas;
    }

    private ConfigurableApplicationContext levantar(String ruta) {
        return new SpringApplicationBuilder(EnComunidadApplication.class)
                .run(conexion.argumentos("--server.port=0", "--encomunidad.directorio.ruta=" + ruta));
    }

    private Throwable causaAlLevantar(String ruta) {
        Throwable error = assertThrows(RuntimeException.class, () -> levantar(ruta));
        while (error.getCause() != null) {
            error = error.getCause();
        }
        return error;
    }

    private long contar(String tabla) throws SQLException {
        try (Connection c = conexion.abrir();
                ResultSet r = c.createStatement().executeQuery("select count(*) from " + tabla)) {
            r.next();
            return r.getLong(1);
        }
    }

    /** Todo salvo los identificadores al azar, que cambian en cada lectura del archivo. */
    private static Ficha comparable(Ficha f, String id) {
        Institucion i = f.institucion();
        List<Atencion> atenciones = f.atenciones().stream().map(a -> new Atencion(CUALQUIERA, new Sede(CUALQUIERA,
                a.sede().localidad(), a.sede().direccion(), a.sede().punto(), a.sede().precision()), a.principal())).toList();
        return new Ficha(new Institucion(id, i.nombre(), i.localidad(), i.tipo(), i.punto(), i.funciones(),
                        i.necesidades(), i.recurseros()),
                atenciones, f.alias(), f.gestion(), f.fuentes(), f.revisada(),
                f.datos().stream().map(d -> new Dato(CUALQUIERA, d.campo(), d.valor(), d.fuente(), d.vigencia(),
                        d.aclaracion())).toList(),
                f.coberturas().stream().map(c -> new Cobertura(CUALQUIERA, atenciones.getFirst(), c.funcion(), c.localidades(),
                        c.fuente(), c.vigencia())).toList());
    }

    private static ObjectNode demo() throws IOException {
        return (ObjectNode) JsonMapper.shared().readTree(Files.readString(Path.of("src/main/resources/directorio-demo.json")));
    }

    private String guardar(ObjectNode directorio) throws IOException {
        return Files.writeString(carpeta.resolve("directorio.json"), directorio.toString()).toString();
    }
}
