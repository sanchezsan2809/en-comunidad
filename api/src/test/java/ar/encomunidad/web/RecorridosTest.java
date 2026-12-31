package ar.encomunidad.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.BaseDePrueba;
import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.web.Navegador.Respuesta;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** RF-31 a RF-33 y RF-38 por HTTP. La aplicación trae un borrador; los publicados los arma cada prueba. */
@PruebaHttp
@ExtendWith(OutputCaptureExtension.class)
class RecorridosTest {

    private static final String CONSULTA = "/api/v1/recorridos/consulta";
    private static final String CONSUMO = "consumo-problematico";
    private static final String ESCUELA = Numeros.id("6");

    @LocalServerPort
    private int puerto;

    @Autowired
    private Cuentas cuentas;

    @Autowired
    private JdbcTemplate base;

    private Navegador nadie;
    private Navegador revision;

    @BeforeEach
    void preparar() throws Exception {
        nadie = new Navegador(puerto);
        revision = Navegador.con(puerto, Navegador.crear(cuentas, Rol.REVISION));
        base.execute("""
                insert into situacion values ('publicada', 'Situación publicada (ficticia)');
                insert into recorrido (id, situacion, version, estado, fuente_nombre) values
                    ('00000000-0000-4000-8000-000000000001', 'publicada', 1, 'BORRADOR', 'Guía ficticia'),
                    ('00000000-0000-4000-8000-000000000002', 'publicada', 2, 'BORRADOR', 'Guía ficticia');
                insert into paso (id, recorrido, orden, accion, pagina)
                    select id, id, 1, 'Escuchar', 10 from recorrido where situacion = 'publicada';
                update recorrido set estado = 'PUBLICADO', validado_por = 'Coordinación (ficticia)', validado = '2026-12-31'
                    where situacion = 'publicada' and version = 1""");
    }

    /** Lo publicado no se borra: hay que apagar por un momento las reglas de la base. */
    @AfterEach
    void limpiar() {
        base.execute("""
                set session_replication_role = replica;
                delete from paso where recorrido in (select id from recorrido where situacion = 'publicada');
                delete from recorrido where situacion = 'publicada';
                delete from situacion where codigo = 'publicada';
                set session_replication_role = default""");
    }

    @Test
    @DisplayName("Sin cuenta, o con una de consulta, se ve lo publicado. Los borradores, solo quienes revisan")
    void situaciones() throws Exception {
        Navegador consulta = Navegador.con(puerto, Navegador.crear(cuentas, Rol.CONSULTA));
        Navegador administracion = Navegador.con(puerto, Navegador.crear(cuentas, Rol.ADMINISTRACION));
        List<String> publicadas = List.of("publicada 1 PUBLICADO");
        assertEquals(publicadas, listar(nadie));
        assertEquals(publicadas, listar(consulta));
        List<String> todas = List.of(CONSUMO + " 1 BORRADOR", "publicada 1 PUBLICADO", "publicada 2 BORRADOR");
        assertEquals(todas, listar(revision));
        assertEquals(todas, listar(administracion));
    }

    @Test
    @DisplayName("Un borrador ajeno responde lo mismo que uno que no existe, sin repetir lo pedido")
    void borradorOculto() throws Exception {
        Navegador consulta = Navegador.con(puerto, Navegador.crear(cuentas, Rol.CONSULTA));
        Respuesta inexistente = nadie.pedir("POST", CONSULTA, pedido("no-existe", Map.of()));
        assertEquals(404, inexistente.estado());
        assertEquals("recorrido-inexistente", inexistente.codigo());
        for (Navegador sinPermiso : List.of(nadie, consulta)) {
            assertEquals(inexistente.cuerpo(), sinPermiso.pedir("POST", CONSULTA, pedido(CONSUMO, Map.of())).cuerpo());
            assertEquals(inexistente.cuerpo(), sinPermiso.pedir("POST", CONSULTA, conVersion("publicada", 2)).cuerpo());
        }
        assertEquals(1, revision.pedir("POST", CONSULTA, pedido("publicada", Map.of())).cuerpo().at("/situacion/version").asInt());
        assertEquals(2, revision.pedir("POST", CONSULTA, conVersion("publicada", 2)).cuerpo().at("/situacion/version").asInt());
    }

    @Test
    @DisplayName("Sin sesión se consulta uno publicado, que dice quién lo validó y no se guarda en el navegador")
    void sinSesion() throws Exception {
        nadie.pedir("GET", "/api/v1/sesion");
        String token = nadie.cookies.get("XSRF-TOKEN");
        HttpResponse<String> r = enviar(JsonMapper.shared().writeValueAsString(pedido("publicada", Map.of())), token);
        JsonNode cuerpo = JsonMapper.shared().readTree(r.body());
        assertEquals(200, r.statusCode());
        assertEquals(List.of("no-store"), r.headers().allValues("Cache-Control"));
        assertEquals(List.of(), r.headers().allValues("Set-Cookie"));
        assertEquals("PUBLICADO", cuerpo.at("/situacion/estado").asString());
        assertEquals("Coordinación (ficticia)", cuerpo.path("validadoPor").asString());
        assertEquals("2026-12-31", cuerpo.path("validado").asString());
        assertEquals("Guía ficticia", cuerpo.at("/fuente/nombre").asString());

        Respuesta sinToken = nadie.enviar("POST", CONSULTA, pedido("publicada", Map.of()), Optional.empty());
        assertEquals("csrf-invalido", sinToken.codigo());
    }

    @Test
    @DisplayName("Las respuestas dejan solo los pasos que corresponden, y lo que falta contestar se dice")
    void pasosSegunElContexto() throws Exception {
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10), ordenes(Map.of()));
        assertEquals(List.of(1, 2, 4, 5, 7, 8, 9, 10),
                ordenes(Map.of("edad", "MENOR_DE_18", "gestion", "ESTATAL", "conEquipoDeOrientacion", true)));
        assertEquals(List.of(1, 3, 4, 6, 8, 10),
                ordenes(Map.of("edad", "ADULTA", "gestion", "PRIVADA", "conEquipoDeOrientacion", false)));
        // Falta que el Programa diga qué Inspección corresponde.
        assertEquals(List.of(1, 2, 3, 4, 7, 8, 9, 10), ordenes(Map.of("gestion", "COMUNITARIA")));
        JsonNode r = revision.pedir("POST", CONSULTA, pedido(CONSUMO, Map.of())).cuerpo();
        assertEquals("[\"EDAD\"]", r.at("/pasos/8/dependeDe").toString());
        assertEquals("[]", r.at("/pasos/7/dependeDe").toString());
        assertEquals("BORRADOR", r.at("/situacion/estado").asString());
        assertTrue(r.path("validadoPor").isNull());
        assertTrue(r.at("/pasos/0/resolucion").isNull());
    }

    @Test
    @DisplayName("Cada destino dice quién cumple la función para la localidad de la escuela, sin contactos")
    void organismos() throws Exception {
        String localidad = nadie.pedir("GET", "/api/v1/instituciones/" + ESCUELA).cuerpo().at("/institucion/localidad").asString();
        assertEquals("FALTA_CARGAR", servicioLocal().path("resultado").asString());
        try {
            asignar("servicio-zonal", localidad);
            JsonNode respaldo = servicioLocal();
            assertEquals("POR_RESPALDO", respaldo.path("resultado").asString());
            assertEquals("servicio-local", respaldo.at("/funcion/codigo").asString());
            assertEquals("servicio-zonal", respaldo.at("/organismos/0/cobertura/funcion/codigo").asString());

            asignar("servicio-local", null);
            assertEquals("SIN_TERRITORIO", servicioLocal().path("resultado").asString());

            base.update("insert into cobertura_localidad select id, ? from cobertura where funcion = 'servicio-local'", localidad);
            JsonNode local = servicioLocal();
            assertEquals("EN_LA_LOCALIDAD", local.path("resultado").asString());
            assertEquals(Numeros.id("7"), local.at("/organismos/0/institucion/id").asString());
            assertFalse(local.toString().contains("0230"), "sin teléfonos");
            assertFalse(local.toString().contains("@"), "sin correos");

            base.update("update cobertura set vigencia = 'DESCARTADO' where funcion = 'servicio-local'");
            assertEquals("POR_RESPALDO", servicioLocal().path("resultado").asString());
        } finally {
            base.update("delete from cobertura_localidad where cobertura in"
                    + " (select id from cobertura where funcion in ('servicio-local', 'servicio-zonal'))");
            base.update("delete from cobertura where funcion in ('servicio-local', 'servicio-zonal')");
        }
    }

    @Test
    @DisplayName("Lo que falta o no es válido responde un error que no repite lo enviado")
    void invalidos() throws Exception {
        Respuesta escuela = revision.pedir("POST", CONSULTA, Map.of("situacion", CONSUMO, "escuela", "escuela-secreta"));
        assertEquals("institucion-inexistente", escuela.codigo());
        assertFalse(escuela.cuerpo().toString().contains("escuela-secreta"));
        assertEquals("dato-invalido", revision.pedir("POST", CONSULTA, Map.of()).codigo());
        for (Object malo : List.of(Map.of("situacion", CONSUMO), pedido(CONSUMO, Map.of("edad", "17")),
                pedido(CONSUMO, Map.of("gestion", "OTRA")))) {
            Respuesta r = revision.pedir("POST", CONSULTA, malo);
            assertEquals(400, r.estado());
            assertFalse(r.cuerpo().toString().contains(CONSUMO));
        }
    }

    @Test
    @DisplayName("ADR 12: ni un pedido mal formado ni un error de la base dejan la situación en un registro")
    void sinRastro(CapturedOutput salida) throws Exception {
        nadie.pedir("GET", "/api/v1/sesion");
        String token = nadie.cookies.get("XSRF-TOKEN");
        String cuerpo = JsonMapper.shared().writeValueAsString(pedido(CONSUMO, Map.of()));
        assertEquals(400, enviar(cuerpo.replace("}", ""), token).statusCode());
        assertEquals(400, enviar(cuerpo.replace("\"contexto\":{}", "\"contexto\":\"" + CONSUMO + "\""), token).statusCode());
        assertEquals(400, enviar("\"" + CONSUMO + "\"", token).statusCode());
        assertEquals(200, revision.pedir("POST", CONSULTA, pedido(CONSUMO, Map.of())).estado());

        base.execute("alter table paso rename to paso_de_prueba");
        try {
            Respuesta r = revision.pedir("POST", CONSULTA, pedido(CONSUMO, Map.of()));
            assertEquals(500, r.estado());
            assertFalse(r.cuerpo().toString().contains(CONSUMO));
        } finally {
            base.execute("alter table paso_de_prueba rename to paso");
        }
        assertTrue(salida.getAll().contains("Error inesperado"), "el error se registra");
        for (String registro : List.of(salida.getAll(), BaseDePrueba.registros())) {
            assertFalse(registro.contains(CONSUMO), "sin la situación");
            assertFalse(registro.contains(ESCUELA), "sin la escuela");
        }
    }

    private JsonNode servicioLocal() throws Exception {
        return revision.pedir("POST", CONSULTA, pedido(CONSUMO, Map.of())).cuerpo().at("/pasos/8/resolucion");
    }

    /** A la institución 7, en su sede principal. */
    private void asignar(String funcion, String localidad) {
        base.update("insert into cobertura (id, atencion, funcion, vigencia) select gen_random_uuid(), id, ?, 'POR_CONFIRMAR'"
                + " from atencion where principal and institucion = ?::uuid", funcion, Numeros.id("7"));
        if (localidad != null) {
            base.update("insert into cobertura_localidad select id, ? from cobertura where funcion = ?", localidad, funcion);
        }
    }

    private List<Integer> ordenes(Map<String, Object> contexto) throws Exception {
        JsonNode pasos = revision.pedir("POST", CONSULTA, pedido(CONSUMO, contexto)).cuerpo().path("pasos");
        return StreamSupport.stream(pasos.spliterator(), false).map(p -> p.path("orden").asInt()).toList();
    }

    private static List<String> listar(Navegador quien) throws Exception {
        JsonNode situaciones = quien.pedir("GET", "/api/v1/recorridos/situaciones").cuerpo().path("situaciones");
        return StreamSupport.stream(situaciones.spliterator(), false).map(s -> s.path("codigo").asString() + " "
                + s.path("version").asInt() + " " + s.path("estado").asString()).toList();
    }

    private static Map<String, Object> pedido(String situacion, Map<String, Object> contexto) {
        return Map.of("situacion", situacion, "escuela", ESCUELA, "contexto", contexto);
    }

    private static Map<String, Object> conVersion(String situacion, int version) {
        Map<String, Object> pedido = new HashMap<>(pedido(situacion, Map.of()));
        pedido.put("version", version);
        return pedido;
    }

    /** Como llega por la red, para poder mandar algo mal formado y ver las cabeceras. */
    private HttpResponse<String> enviar(String cuerpo, String token) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + CONSULTA))
                .header("Content-Type", "application/json").header("Cookie", "XSRF-TOKEN=" + token)
                .header("X-XSRF-TOKEN", token).POST(BodyPublishers.ofString(cuerpo)).build(), BodyHandlers.ofString());
    }
}
