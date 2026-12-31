package ar.encomunidad.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.BaseDePrueba;
import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.web.Navegador.Respuesta;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/** Acuerdos por HTTP, sin pasar por la web (RF-35). Con una propiedad propia tiene su base. */
@PruebaHttp
@TestPropertySource(properties = "prueba=acuerdos")
@ExtendWith(OutputCaptureExtension.class)
class AcuerdosTest {

    private static final String RUTA = "/api/v1/acuerdos";
    private static final Map<String, Object> CONSTANCIA = Map.of("cargo", "Dirección ficticia", "medio", "NOTA", "fecha", "2026-12-01");

    @LocalServerPort
    private int puerto;

    @Autowired
    private Cuentas cuentas;

    @Autowired
    private JdbcTemplate base;

    /** Dos instituciones nuevas en cada prueba: así no importan las cuentas que dejó otra. */
    private String escuela;
    private String centro;
    private Navegador deLaEscuela;
    private Navegador delCentro;
    private Navegador revision;
    private Navegador ajena;

    @BeforeEach
    void preparar() throws Exception {
        escuela = institucion();
        centro = institucion();
        deLaEscuela = con(Rol.CONSULTA, escuela);
        delCentro = con(Rol.CONSULTA, centro);
        revision = con(Rol.REVISION, null);
        ajena = con(Rol.CONSULTA, institucion());
    }

    @Test
    @DisplayName("Dos cuentas: la que carga ya aceptó, vale con la segunda y se ve igual desde las dos fichas")
    void dosCuentas() throws Exception {
        JsonNode a = cargar(deLaEscuela);
        assertEquals("EN_CONFIRMACION", a.get("situacion").asString());
        assertEquals(1, a.at("/pendiente/conformidades").size());
        assertEquals("CUENTA", a.at("/pendiente/conformidades/0/forma").asString());
        assertTrue(a.at("/partes/0/acepta").isNull(), "la que cargó ya aceptó");
        assertEquals("conformidad-repetida", aceptar(deLaEscuela, a, 1, escuela, null).codigo());

        assertEquals("CUENTA", uno(delCentro, centro).at("/partes/1/acepta").asString());
        Respuesta r = aceptar(delCentro, a, 1, centro, null);
        assertEquals(200, r.estado(), r.cuerpo().toString());
        assertEquals("VIGENTE", r.cuerpo().get("situacion").asString());
        assertTrue(r.cuerpo().get("pendiente").isNull());
        assertEquals(uno(revision, escuela), uno(revision, centro));
    }

    @Test
    @DisplayName("Una cuenta y una constancia, y después la cuenta la ratifica")
    void cuentaYConstancia() throws Exception {
        String sinCuenta = institucion();
        JsonNode a = deLaEscuela.pedir("POST", RUTA, nuevo(escuela, sinCuenta, null)).cuerpo();
        JsonNode vigente = aceptar(revision, a, 1, sinCuenta, CONSTANCIA).cuerpo();
        assertEquals("VIGENTE", vigente.get("situacion").asString());
        JsonNode conformidad = de(vigente.at("/vigente/conformidades"), sinCuenta);
        assertEquals("CONSTANCIA", conformidad.get("forma").asString());
        assertEquals("Dirección ficticia", conformidad.at("/constancia/cargo").asString());

        Navegador nueva = con(Rol.CONSULTA, sinCuenta);
        assertEquals("CUENTA", uno(nueva, sinCuenta).at("/partes/1/acepta").asString());
        JsonNode ratificado = aceptar(nueva, a, 1, sinCuenta, null).cuerpo();
        conformidad = de(ratificado.at("/vigente/conformidades"), sinCuenta);
        assertEquals("CUENTA", conformidad.get("forma").asString());
        assertEquals("NOTA", conformidad.at("/constancia/medio").asString());
        assertEquals(2, ratificado.at("/vigente/conformidades").size());
        assertEquals("RATIFICACION", historial(nueva, a).at("/cambios/0/que").asString());
    }

    @Test
    @DisplayName("Dos constancias: si carga quien revisa, no aceptó nadie")
    void dosConstancias() throws Exception {
        JsonNode a = cargar(revision);
        assertEquals(0, a.at("/pendiente/conformidades").size());
        assertEquals("CONSTANCIA", a.at("/partes/0/acepta").asString());
        assertEquals("EN_CONFIRMACION", aceptar(revision, a, 1, escuela, CONSTANCIA).cuerpo().get("situacion").asString());
        assertEquals("VIGENTE", aceptar(revision, a, 1, centro, CONSTANCIA).cuerpo().get("situacion").asString());
        JsonNode cambios = historial(revision, a).get("cambios");
        assertEquals(List.of("CONFORMIDAD", "CONFORMIDAD", "CARGA"), cambios.valueStream().map(c -> c.get("que").asString()).toList());
        assertTrue(cambios.at("/0/usuario").asString().contains("@"));
        assertTrue(historial(deLaEscuela, a).at("/cambios/0/usuario").isNull(), "los correos son para quienes revisan");
    }

    @Test
    @DisplayName("Quien representa a una parte no deja constancia por la otra, ni con rol de revisión o administración")
    void representanteQueRevisa() throws Exception {
        for (Rol rol : List.of(Rol.REVISION, Rol.ADMINISTRACION)) {
            Navegador ambas = con(rol, escuela);
            JsonNode a = cargar(ambas);
            assertEquals(1, a.at("/pendiente/conformidades").size(), "cargar fue la conformidad de la suya");
            assertTrue(a.at("/partes/1/acepta").isNull());
            for (Object constancia : new Object[] {CONSTANCIA, null}) {
                assertEquals("sin-permiso", aceptar(ambas, a, 1, centro, constancia).codigo());
                assertEquals("sin-permiso", ambas.pedir("POST", ruta(a) + "/versiones/1/rechazo", decision(centro, constancia)).codigo());
                assertEquals("sin-permiso", ambas.pedir("POST", ruta(a) + "/baja", decision(centro, constancia)).codigo());
                assertEquals("sin-permiso", ambas.pedir("PUT", ruta(a) + "/partes/" + centro, contacto(constancia)).codigo());
            }
            assertEquals("sin-permiso", aceptar(ambas, a, 1, escuela, CONSTANCIA).codigo());
            assertEquals(1, uno(revision, a, escuela).at("/pendiente/conformidades").size());
        }
    }

    @Test
    @DisplayName("Una cuenta ajena no ve lo pendiente ni puede cambiar nada, llamando directo a la API")
    void ajena() throws Exception {
        JsonNode a = cargar(deLaEscuela);
        assertEquals(0, acuerdos(ajena, escuela).size());
        assertEquals("sin-permiso", ajena.pedir("POST", RUTA, nuevo(escuela, centro, null)).codigo());
        for (Respuesta r : intentarTodo(a)) {
            assertEquals(404, r.estado());
            assertEquals("acuerdo-inexistente", r.codigo());
        }
        aceptar(delCentro, a, 1, centro, null);
        delCentro.pedir("POST", ruta(a) + "/versiones", version("Un cambio (ficticio)", null));

        JsonNode visto = uno(ajena, escuela);
        assertEquals("VIGENTE", visto.get("situacion").asString());
        assertTrue(visto.get("pendiente").isNull());
        assertFalse(visto.get("veHistorial").asBoolean() || visto.get("puedeProponer").asBoolean() || visto.get("puedeBorrarTextos").asBoolean());
        assertFalse(visto.toString().contains("Un cambio (ficticio)"));
        for (Respuesta r : intentarTodo(a)) {
            assertEquals(403, r.estado());
            assertEquals("sin-permiso", r.codigo());
        }
        assertEquals("Acompañar trayectorias", uno(revision, escuela).at("/vigente/proposito").asString());
        assertEquals(1, uno(revision, escuela).at("/pendiente/conformidades").size());
    }

    private List<Respuesta> intentarTodo(JsonNode a) throws Exception {
        List<Respuesta> intentos = new ArrayList<>(List.of(ajena.pedir("GET", ruta(a) + "/historial"),
                ajena.pedir("POST", ruta(a) + "/borrado"),
                ajena.pedir("POST", ruta(a) + "/versiones", version("Otro", null))));
        for (Object constancia : new Object[] {CONSTANCIA, null}) {
            intentos.add(aceptar(ajena, a, 1, centro, constancia));
            intentos.add(ajena.pedir("POST", ruta(a) + "/versiones/1/rechazo", decision(centro, constancia)));
            intentos.add(ajena.pedir("POST", ruta(a) + "/baja", decision(centro, constancia)));
            intentos.add(ajena.pedir("PUT", ruta(a) + "/partes/" + centro, contacto(constancia)));
        }
        return intentos;
    }

    @Test
    @DisplayName("Sin cuenta, la respuesta es la misma exista o no, y la ficha no dice nada")
    void sinCuenta() throws Exception {
        JsonNode a = vigente();
        Navegador nadie = new Navegador(puerto);
        String otro = UUID.randomUUID().toString();
        for (String ruta : List.of("/api/v1/instituciones/%s/acuerdos", RUTA + "/%s/historial")) {
            String real = ruta.contains("instituciones") ? escuela : a.get("id").asString();
            Respuesta existe = nadie.pedir("GET", ruta.formatted(real));
            assertEquals("sin-sesion", existe.codigo());
            assertEquals(401, existe.estado());
            assertEquals(nadie.pedir("GET", ruta.formatted(otro)).cuerpo().get("detail"), existe.cuerpo().get("detail"));
        }
        assertFalse(nadie.pedir("GET", "/api/v1/instituciones/" + escuela).cuerpo().toString().toLowerCase().contains("acuerdo"));
    }

    @Test
    @DisplayName("La versión vigente no cambia mientras hay otra pendiente")
    void renovacion() throws Exception {
        JsonNode a = vigente();
        String vencimiento = LocalDate.now().plusYears(1).toString();
        JsonNode con = deLaEscuela.pedir("POST", ruta(a) + "/versiones", version("Talleres", vencimiento)).cuerpo();
        assertEquals("Acompañar trayectorias", con.at("/vigente/proposito").asString());
        assertEquals("Talleres", con.at("/pendiente/proposito").asString());
        assertFalse(con.get("puedeProponer").asBoolean());
        assertEquals("version-abierta", delCentro.pedir("POST", ruta(a) + "/versiones", version("Otro", null)).codigo());

        JsonNode rechazado = delCentro.pedir("POST", ruta(a) + "/versiones/2/rechazo", decision(centro, null)).cuerpo();
        assertEquals("VIGENTE", rechazado.get("situacion").asString());
        assertEquals("RECHAZADA", rechazado.at("/anteriores/0/estado").asString());
        assertEquals("version-resuelta", aceptar(delCentro, a, 2, centro, null).codigo());

        delCentro.pedir("POST", ruta(a) + "/versiones", version("Talleres", vencimiento));
        JsonNode renovado = aceptar(deLaEscuela, a, 3, escuela, null).cuerpo();
        assertEquals("Talleres", renovado.at("/vigente/proposito").asString());
        assertEquals(vencimiento, renovado.at("/vigente/vencimiento").asString());
        assertEquals(List.of("RECHAZADA", "REEMPLAZADA"),
                renovado.get("anteriores").valueStream().map(v -> v.get("estado").asString()).toList());
        assertEquals(0, uno(ajena, escuela).get("anteriores").size());
    }

    @Test
    @DisplayName("No se acepta una versión cuyo vencimiento ya pasó")
    void vencida() throws Exception {
        JsonNode a = cargar(deLaEscuela);
        base.execute("alter table acuerdo_version disable trigger version_intacta");
        try {
            base.update("update acuerdo_version set vencimiento = current_date - 5 where acuerdo = ?", id(a));
        } finally {
            base.execute("alter table acuerdo_version enable trigger version_intacta");
        }
        Respuesta r = aceptar(delCentro, a, 1, centro, null);
        assertEquals(409, r.estado());
        assertEquals("version-vencida", r.codigo());
        assertTrue(uno(delCentro, centro).at("/partes/1/acepta").isNull());
        assertEquals("dato-invalido", deLaEscuela.pedir("POST", RUTA, nuevo(escuela, centro, "2026-01-01")).codigo());
    }

    @Test
    @DisplayName("Dos conformidades simultáneas dejan una sola versión vigente, sin duplicados")
    void simultaneas() throws Exception {
        try (ExecutorService hilos = Executors.newFixedThreadPool(4)) {
            for (int vuelta = 0; vuelta < 5; vuelta++) {
                JsonNode a = cargar(revision);
                aceptar(revision, a, 1, escuela, CONSTANCIA);
                aceptar(revision, a, 1, centro, CONSTANCIA);
                assertEquals(200, revision.pedir("POST", ruta(a) + "/versiones", version("Talleres", null)).estado());
                List<Callable<Respuesta>> pedidos = List.of(
                        () -> aceptar(deLaEscuela, a, 2, escuela, null),
                        () -> aceptar(delCentro, a, 2, centro, null),
                        () -> aceptar(revision, a, 2, centro, CONSTANCIA));
                List<Integer> estados = new ArrayList<>();
                for (Future<Respuesta> f : hilos.invokeAll(pedidos)) {
                    estados.add(f.get().estado());
                }
                assertTrue(estados.stream().allMatch(e -> e == 200 || e == 409), estados.toString());
                assertEquals(200, estados.getFirst());
                assertEquals(List.of("REEMPLAZADA", "VIGENTE"), base.queryForList(
                        "select estado from acuerdo_version where acuerdo = ? order by numero", String.class, id(a)));
                assertEquals(2, base.queryForObject(
                        "select count(*) from acuerdo_conformidad where acuerdo = ? and version = 2", Integer.class, id(a)));
            }
        }
    }

    @Test
    @DisplayName("Cada parte cambia su contacto sola, y la otra lo ve en el historial")
    void contacto() throws Exception {
        JsonNode a = vigente();
        assertEquals("dato-invalido", delCentro.pedir("PUT", ruta(a) + "/partes/" + centro, Map.of("cargo", "X", "via", "1")).codigo());
        assertEquals("sin-permiso", deLaEscuela.pedir("PUT", ruta(a) + "/partes/" + centro, contacto(null)).codigo());
        JsonNode con = delCentro.pedir("PUT", ruta(a) + "/partes/" + centro, contacto(null)).cuerpo();
        assertEquals("Coordinación nueva", con.at("/partes/1/contacto/cargo").asString());
        assertEquals("VIGENTE", con.get("situacion").asString());
        JsonNode cambio = historial(deLaEscuela, a).at("/cambios/0");
        assertEquals("CONTACTO", cambio.get("que").asString());
        assertEquals(centro, cambio.get("institucion").asString());
        assertFalse(historial(deLaEscuela, a).toString().contains("Coordinación nueva"));
    }

    @Test
    @DisplayName("Rechazar, cambiar el contacto o dar de baja por constancia, solo si la parte no tiene cuenta")
    void porConstancia() throws Exception {
        String sinCuenta = institucion();
        JsonNode a = deLaEscuela.pedir("POST", RUTA, nuevo(escuela, sinCuenta, null)).cuerpo();
        String ruta = ruta(a);
        assertEquals("sin-permiso", revision.pedir("POST", ruta + "/versiones/1/rechazo", decision(escuela, CONSTANCIA)).codigo());
        assertEquals("sin-permiso", revision.pedir("POST", ruta + "/baja", decision(sinCuenta, null)).codigo());
        Map<String, Object> futura = new HashMap<>(CONSTANCIA);
        futura.put("fecha", LocalDate.now().plusDays(3).toString());
        assertEquals("dato-invalido", aceptar(revision, a, 1, sinCuenta, futura).codigo());
        for (String falta : CONSTANCIA.keySet()) {
            Map<String, Object> incompleta = new HashMap<>(CONSTANCIA);
            incompleta.remove(falta);
            assertEquals("dato-invalido", aceptar(revision, a, 1, sinCuenta, incompleta).codigo(), falta);
        }
        assertEquals(200, revision.pedir("POST", ruta + "/versiones/1/rechazo", decision(sinCuenta, CONSTANCIA)).estado());
        assertEquals(200, revision.pedir("PUT", ruta + "/partes/" + sinCuenta, contacto(CONSTANCIA)).estado());
        JsonNode baja = revision.pedir("POST", ruta + "/baja", decision(sinCuenta, CONSTANCIA)).cuerpo();
        assertEquals("DE_BAJA", baja.get("situacion").asString());
        JsonNode cambios = historial(deLaEscuela, a).get("cambios");
        for (int i = 0; i < 3; i++) {
            assertEquals("Dirección ficticia", cambios.get(i).at("/constancia/cargo").asString());
        }
    }

    @Test
    @DisplayName("La baja la decide una sola parte y es final")
    void baja() throws Exception {
        JsonNode a = vigente();
        assertEquals("DE_BAJA", delCentro.pedir("POST", ruta(a) + "/baja", decision(centro, null)).cuerpo().get("situacion").asString());
        assertEquals("acuerdo-de-baja", deLaEscuela.pedir("POST", ruta(a) + "/versiones", version("Otro", null)).codigo());
        assertEquals("acuerdo-de-baja", deLaEscuela.pedir("POST", ruta(a) + "/baja", decision(escuela, null)).codigo());
        JsonNode visto = uno(ajena, centro);
        assertEquals("DE_BAJA", visto.get("situacion").asString());
        assertFalse(visto.get("baja").isNull());
        JsonNode propio = uno(delCentro, centro);
        assertTrue(propio.at("/partes/1/decide").isNull());
        assertFalse(propio.get("puedeProponer").asBoolean());
    }

    @Test
    @DisplayName("ADR 14: borrar los textos los saca de todas las tablas, y queda quién hizo cada cosa")
    void borrado() throws Exception {
        String dato = "Persona Inventada";
        Map<String, Object> nuevo = new HashMap<>(nuevo(escuela, centro, null));
        nuevo.put("proposito", dato);
        nuevo.put("partes", List.of(parte(escuela, dato, dato), parte(centro, dato, dato)));
        JsonNode a = revision.pedir("POST", RUTA, nuevo).cuerpo();
        aceptar(revision, a, 1, escuela, Map.of("cargo", dato, "medio", "CORREO", "fecha", "2026-12-01"));
        assertTrue(filasCon(dato) >= 4);

        assertEquals("sin-permiso", deLaEscuela.pedir("POST", ruta(a) + "/borrado").codigo());
        JsonNode borrado = revision.pedir("POST", ruta(a) + "/borrado").cuerpo();
        assertTrue(borrado.get("borrado").asBoolean());
        assertEquals("DE_BAJA", borrado.get("situacion").asString());
        assertEquals(0, filasCon(dato));
        assertEquals(3, historial(revision, a).get("cambios").size());
        assertEquals("acuerdo-de-baja", revision.pedir("POST", ruta(a) + "/borrado").codigo());
    }

    private int filasCon(String texto) {
        int filas = 0;
        for (String tabla : base.queryForList("select table_name from information_schema.tables where table_schema = 'public'", String.class)) {
            filas += base.queryForObject("select count(*) from \"" + tabla + "\" t where t::text like ?", Integer.class, "%" + texto + "%");
        }
        return filas;
    }

    @Test
    @DisplayName("Ni los errores ni los registros citan lo que se escribió")
    void sinCitar(CapturedOutput salida) throws Exception {
        String dato = "Persona Reservada";
        Map<String, Object> malo = new HashMap<>(nuevo(escuela, centro, null));
        malo.put("proposito", dato + " x".repeat(400));
        assertEquals("dato-invalido", revision.pedir("POST", RUTA, malo).codigo());
        malo.put("proposito", dato);
        malo.put("vencimiento", dato);
        assertEquals("pedido-invalido", revision.pedir("POST", RUTA, malo).codigo());
        malo.remove("vencimiento");
        malo.put("partes", List.of(parte(escuela, dato, "1"), parte(escuela, dato, "1")));
        assertEquals("dato-invalido", revision.pedir("POST", RUTA, malo).codigo());
        malo.put("partes", List.of(parte(escuela, dato, "1"), parte(UUID.randomUUID().toString(), dato, "1")));
        assertEquals("dato-invalido", revision.pedir("POST", RUTA, malo).codigo());
        malo.put("partes", List.of(parte(escuela, dato, "1"), parte(centro, dato, "1")));
        base.execute("alter table cambio_de_acuerdo rename to otra");
        try {
            Respuesta r = revision.pedir("POST", RUTA, malo);
            assertEquals(500, r.estado());
            assertFalse(r.cuerpo().toString().contains(dato));
        } finally {
            base.execute("alter table otra rename to cambio_de_acuerdo");
        }
        assertEquals(0, filasCon(dato), "sin su registro, tampoco se guarda el acuerdo");
        assertFalse(salida.getAll().contains(dato));
        assertFalse(BaseDePrueba.registros().contains(dato));
    }

    private Navegador con(Rol rol, String institucion) throws Exception {
        Usuario usuario = Navegador.crear(cuentas, rol);
        if (institucion != null) {
            cuentas.modificar(usuario.id(), u -> u.conInstitucion(Optional.of(UUID.fromString(institucion))), false);
        }
        return Navegador.con(puerto, usuario);
    }

    /** Copia la escuela de la demostración con otro id. */
    private String institucion() {
        UUID id = UUID.randomUUID();
        UUID modelo = UUID.fromString(Numeros.id("6"));
        base.update("insert into institucion (id, nombre, tipo) select ?, nombre, tipo from institucion where id = ?", id, modelo);
        base.update("insert into atencion (id, institucion, sede, principal) select gen_random_uuid(), ?, sede, true from atencion "
                + "where institucion = ? and principal", id, modelo);
        return id.toString();
    }

    private JsonNode cargar(Navegador quien) throws Exception {
        Respuesta r = quien.pedir("POST", RUTA, nuevo(escuela, centro, null));
        assertEquals(201, r.estado(), r.cuerpo().toString());
        return r.cuerpo();
    }

    private JsonNode vigente() throws Exception {
        JsonNode a = cargar(deLaEscuela);
        return aceptar(delCentro, a, 1, centro, null).cuerpo();
    }

    private static Map<String, Object> nuevo(String una, String otra, String vencimiento) {
        Map<String, Object> nuevo = new HashMap<>(version("Acompañar trayectorias", vencimiento));
        nuevo.put("partes", List.of(parte(una, "Dirección", "0230-400-0001"), parte(otra, "Coordinación", "0230-400-0002")));
        nuevo.put("contactoInstitucional", true);
        return nuevo;
    }

    private static Map<String, Object> parte(String institucion, String cargo, String via) {
        return Map.of("institucion", institucion, "cargo", cargo, "via", via);
    }

    private static Map<String, Object> version(String proposito, String vencimiento) {
        Map<String, Object> version = new HashMap<>(Map.of("proposito", proposito));
        version.put("vencimiento", vencimiento);
        return version;
    }

    private static Map<String, Object> decision(String institucion, Object constancia) {
        Map<String, Object> decision = new HashMap<>(Map.of("institucion", institucion));
        decision.put("constancia", constancia);
        return decision;
    }

    private static Map<String, Object> contacto(Object constancia) {
        Map<String, Object> contacto = new HashMap<>(
                Map.of("cargo", "Coordinación nueva", "via", "0230-400-0009", "contactoInstitucional", true));
        contacto.put("constancia", constancia);
        return contacto;
    }

    private static Respuesta aceptar(Navegador quien, JsonNode a, int version, String institucion, Object constancia) throws Exception {
        return quien.pedir("POST", ruta(a) + "/versiones/" + version + "/conformidad", decision(institucion, constancia));
    }

    private static JsonNode historial(Navegador quien, JsonNode a) throws Exception {
        Respuesta r = quien.pedir("GET", ruta(a) + "/historial");
        assertEquals(200, r.estado());
        return r.cuerpo();
    }

    private static JsonNode acuerdos(Navegador quien, String institucion) throws Exception {
        return quien.pedir("GET", "/api/v1/instituciones/" + institucion + "/acuerdos").cuerpo().get("acuerdos");
    }

    private static JsonNode uno(Navegador quien, String institucion) throws Exception {
        JsonNode todos = acuerdos(quien, institucion);
        assertEquals(1, todos.size());
        return todos.get(0);
    }

    private static JsonNode uno(Navegador quien, JsonNode cual, String institucion) throws Exception {
        return acuerdos(quien, institucion).valueStream().filter(a -> a.get("id").equals(cual.get("id"))).findFirst().orElseThrow();
    }

    private static JsonNode de(JsonNode conformidades, String institucion) {
        return conformidades.valueStream().filter(c -> c.get("institucion").asString().equals(institucion)).findFirst().orElseThrow();
    }

    private static String ruta(JsonNode a) {
        return RUTA + "/" + a.get("id").asString();
    }

    private static UUID id(JsonNode a) {
        return UUID.fromString(a.get("id").asString());
    }
}
