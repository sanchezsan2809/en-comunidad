package ar.encomunidad.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.web.Navegador.Respuesta;
import java.time.Instant;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/** Publica de verdad: con una propiedad propia tiene su aplicación y su base, y no altera a las demás pruebas. */
@PruebaHttp
@TestPropertySource(properties = "prueba=revision")
class RevisionTest {

    private static final String RUTA = "/api/v1/propuestas";
    private static final Map<String, Object> DOCUMENTO = Map.of("clase", "DOCUMENTO", "nombre", "Guía ficticia", "fecha", "2026");

    @LocalServerPort
    private int puerto;

    @Autowired
    private Cuentas cuentas;

    @Autowired
    private JdbcTemplate base;

    private Usuario cuentaDeLaRevisora;
    private Navegador autora;
    private Navegador revisora;

    @BeforeEach
    void ingresar() throws Exception {
        autora = Navegador.con(puerto, Navegador.crear(cuentas, Rol.CONSULTA));
        cuentaDeLaRevisora = Navegador.crear(cuentas, Rol.REVISION);
        revisora = Navegador.con(puerto, cuentaDeLaRevisora);
    }

    @Test
    @DisplayName("Una corrección enviada con una cuenta se aprueba con otra y queda publicada con su historial")
    void aprobarCorreccion() throws Exception {
        String institucion = alta("TELEFONO", "0230-400-0100");
        JsonNode viejo = dato(institucion, "TELEFONO", "0230-400-0100");
        JsonNode p = enviar(autora, correccion(institucion, "TELEFONO", "0230-400-0200", viejo));
        assertEquals("dato-invalido", aprobar(p, Map.of("contactoInstitucional", true)).codigo());
        assertEquals("dato-invalido", aprobar(p, Map.of("vigencia", "CONFIRMADO")).codigo());
        assertEquals("dato-invalido", aprobar(p, Map.of("vigencia", "DESCARTADO", "contactoInstitucional", true)).codigo());
        assertEquals("POR_CONFIRMAR", dato(institucion, "TELEFONO", "0230-400-0100").at("/vigencia/estado").asString());

        Respuesta r = aprobar(p, Map.of("vigencia", "CONFIRMADO", "contactoInstitucional", true));
        assertEquals(200, r.estado());
        assertEquals("APROBADA", r.cuerpo().get("estado").asString());
        JsonNode nuevo = dato(institucion, "TELEFONO", "0230-400-0200");
        assertEquals("CONFIRMADO", nuevo.at("/vigencia/estado").asString());
        assertTrue(nuevo.at("/vigencia/desde").asString().matches("\\d{4}-\\d{2}-\\d{2}"));
        assertEquals("Guía ficticia", nuevo.at("/fuente/nombre").asString());
        JsonNode anterior = dato(institucion, "TELEFONO", "0230-400-0100");
        assertEquals("DESCARTADO", anterior.at("/vigencia/estado").asString());
        assertEquals(nuevo.at("/vigencia/desde"), anterior.at("/vigencia/desde"));

        JsonNode cambio = historial(institucion).at("/cambios/0");
        assertEquals("TELEFONO", cambio.get("que").asString());
        assertEquals("0230-400-0100", cambio.get("valorAnterior").asString());
        assertEquals("0230-400-0200", cambio.get("valorNuevo").asString());
        assertEquals("REVISION", cambio.get("rolDelRevisor").asString());
        assertEquals(cuentaDeLaRevisora.correo(), cambio.get("revisor").asString());
        assertFalse(cambio.get("autor").asString().isEmpty());
        assertFalse(cambio.get("autor").equals(cambio.get("revisor")));
        assertEquals("APROBADA", autora.pedir("GET", RUTA + "/mias").cuerpo().at("/propuestas/0/estado").asString());
    }

    @Test
    @DisplayName("Un alta aprobada aparece en el listado sin coordenadas, sin gestión y sin nada inventado")
    void aprobarAlta() throws Exception {
        String institucion = alta("HORARIO", "Lunes de 9 a 10");
        JsonNode ficha = ficha(institucion);
        assertTrue(ficha.at("/institucion/punto").isNull());
        assertTrue(ficha.at("/institucion/gestion").isNull());
        assertTrue(ficha.get("revisada").isNull());
        assertEquals(0, ficha.at("/institucion/funciones").size() + ficha.at("/institucion/necesidades").size());
        assertEquals("Guía ficticia", ficha.at("/fuentes/0/nombre").asString());
        assertTrue(dato(institucion, "HORARIO", "Lunes de 9 a 10").at("/vigencia/desde").isNull());
        JsonNode historial = historial(institucion);
        assertFalse(historial.get("cargaInicial").asBoolean());
        assertEquals("ALTA", historial.at("/cambios/0/que").asString());
        assertEquals(200, revisora.pedir("GET", "/api/v1/instituciones/" + institucion + "/red").estado());

        JsonNode original = historial(Numeros.id("6"));
        assertTrue(original.get("cargaInicial").asBoolean());
        assertEquals(0, original.get("cambios").size());
        assertEquals("institucion-inexistente",
                revisora.pedir("GET", "/api/v1/instituciones/" + UUID.randomUUID() + "/historial").codigo());
    }

    @Test
    @DisplayName("Un atributo se cambia y el valor anterior queda en el historial")
    void aprobarAtributos() throws Exception {
        String institucion = alta("HORARIO", "Lunes de 9 a 10");
        for (String[] caso : new String[][] {{"NOMBRE", "Otro nombre (ficticio)", "nombre"}, {"TIPO", "Clubes de barrio", "tipo"},
                {"LOCALIDAD", "Sur", "localidad"}, {"GESTION", "COMUNITARIA", "gestion"}}) {
            JsonNode antes = ficha(institucion).at("/institucion/" + caso[2]);
            JsonNode p = enviar(autora, atributo(institucion, caso[0], caso[1]));
            assertEquals(200, aprobar(p, Map.of("vigencia", "POR_CONFIRMAR")).estado(), caso[0]);
            assertEquals(caso[1], ficha(institucion).at("/institucion/" + caso[2]).asString());
            assertEquals(antes, historial(institucion).at("/cambios/0/valorAnterior"));
        }
    }

    @Test
    @DisplayName("Un aviso aprobado descarta el dato (RF-36)")
    void aprobarAviso() throws Exception {
        String institucion = alta("CORREO", "nueva@example.com");
        JsonNode p = enviar(autora, aviso(institucion, dato(institucion, "CORREO", "nueva@example.com")));
        assertEquals(200, aprobar(p, Map.of()).estado());
        assertEquals("DESCARTADO", dato(institucion, "CORREO", "nueva@example.com").at("/vigencia/estado").asString());
        JsonNode cambio = historial(institucion).at("/cambios/0");
        assertTrue(cambio.get("valorNuevo").isNull());
        assertEquals("Aviso de una persona usuaria", cambio.at("/fuente/nombre").asString());
    }

    @Test
    @DisplayName("Con una versión vieja o un paso que no corresponde responde 409 y no cambia nada (RNF-07)")
    void conflictos() throws Exception {
        String institucion = alta("HORARIO", "Lunes de 9 a 10");
        JsonNode p = enviar(autora, correccion(institucion, "HORARIO", "Lunes de 9 a 11", null));
        assertEquals("dato-invalido", resolver(revisora, p, "aprobacion", Map.of("vigencia", "CONFIRMADO")).codigo());
        assertEquals("propuesta-modificada", resolver(revisora, p, "rechazo", Map.of("version", 7, "motivo", "YA_FIGURA")).codigo());
        assertEquals("propuesta-inexistente", revisora.pedir("POST", RUTA + "/" + UUID.randomUUID() + "/aprobacion",
                Map.of("version", 0, "vigencia", "CONFIRMADO")).codigo());
        assertEquals("dato-invalido", resolver(revisora, p, "pedido-de-datos", Map.of("version", 0, "pedido", " ")).codigo());

        assertEquals(200, resolver(revisora, p, "pedido-de-datos", Map.of("version", 0, "pedido", "¿En qué página?")).estado());
        Respuesta vieja = aprobar(p, Map.of("vigencia", "CONFIRMADO"));
        assertEquals(409, vieja.estado());
        assertEquals("propuesta-modificada", vieja.codigo());
        assertEquals("transicion-invalida",
                resolver(revisora, p, "aprobacion", Map.of("version", 1, "vigencia", "CONFIRMADO")).codigo());

        Map<String, Object> respuesta = new HashMap<>(correccion(institucion, "HORARIO", "Lunes de 9 a 11", null));
        respuesta.put("respuesta", "En la 3");
        assertEquals(200, resolver(autora, p, "respuesta", respuesta).estado());
        assertEquals(1, historial(institucion).get("cambios").size());
        assertEquals(200, resolver(revisora, p, "aprobacion", Map.of("version", 2, "vigencia", "CONFIRMADO")).estado());
    }

    @Test
    @DisplayName("Si la ficha cambió después de enviada la propuesta, responde 409 y no la pisa")
    void datoModificado() throws Exception {
        String institucion = alta("HORARIO", "Lunes de 9 a 10");
        JsonNode viejo = dato(institucion, "HORARIO", "Lunes de 9 a 10");
        JsonNode primera = enviar(autora, correccion(institucion, "HORARIO", "Lunes de 9 a 11", viejo));
        JsonNode segunda = enviar(autora, correccion(institucion, "HORARIO", "Lunes de 9 a 12", viejo));
        JsonNode aviso = enviar(autora, aviso(institucion, viejo));
        JsonNode igual = enviar(autora, correccion(institucion, "HORARIO", "Lunes de 9 a 11", null));
        JsonNode nombre = enviar(autora, atributo(institucion, "NOMBRE", "Nombre uno (ficticio)"));
        JsonNode otroNombre = enviar(autora, atributo(institucion, "NOMBRE", "Nombre dos (ficticio)"));
        Map<String, Object> decision = Map.of("vigencia", "CONFIRMADO");
        assertEquals(200, aprobar(primera, decision).estado());
        assertEquals(200, aprobar(nombre, decision).estado());
        int cambios = historial(institucion).get("cambios").size();
        for (JsonNode p : List.of(segunda, aviso, igual, otroNombre)) {
            Respuesta r = aprobar(p, decision);
            assertEquals(409, r.estado());
            assertEquals("dato-modificado", r.codigo());
        }
        assertEquals(cambios, historial(institucion).get("cambios").size());
        assertEquals("Nombre uno (ficticio)", ficha(institucion).at("/institucion/nombre").asString());
    }

    @Test
    @DisplayName("De dos aprobaciones simultáneas, una publica y la otra recibe 409")
    void simultaneas() throws Exception {
        String institucion = alta("HORARIO", "Lunes de 9 a 10");
        JsonNode viejo = dato(institucion, "HORARIO", "Lunes de 9 a 10");
        Navegador otra = Navegador.con(puerto, Navegador.crear(cuentas, Rol.ADMINISTRACION));
        Map<String, Object> decision = Map.of("version", 0, "vigencia", "CONFIRMADO");

        JsonNode misma = enviar(autora, correccion(institucion, "HORARIO", "Lunes de 9 a 11", null));
        List<Respuesta> dos = aLaVez(() -> resolver(revisora, misma, "aprobacion", decision),
                () -> resolver(otra, misma, "aprobacion", decision));
        assertEquals(List.of(200, 409), dos.stream().map(Respuesta::estado).sorted().toList());
        assertEquals(2, historial(institucion).get("cambios").size());

        // Dos propuestas distintas que reemplazan el mismo dato.
        JsonNode a = enviar(autora, correccion(institucion, "HORARIO", "Martes de 9 a 11", viejo));
        JsonNode b = enviar(autora, correccion(institucion, "HORARIO", "Martes de 9 a 12", viejo));
        dos = aLaVez(() -> resolver(revisora, a, "aprobacion", decision), () -> resolver(otra, b, "aprobacion", decision));
        assertEquals(List.of(200, 409), dos.stream().map(Respuesta::estado).sorted().toList());
        assertEquals(3, historial(institucion).get("cambios").size());
    }

    @Test
    @DisplayName("Si no se puede registrar el historial, tampoco se publica")
    void todoONada() throws Exception {
        String institucion = alta("HORARIO", "Lunes de 9 a 10");
        JsonNode p = enviar(autora, correccion(institucion, "POBLACION", "Niñez", null));
        String antes = ficha(institucion).toString();
        base.execute("alter table cambio add constraint falla check (que <> 'POBLACION')");
        try {
            assertEquals(500, aprobar(p, Map.of("vigencia", "CONFIRMADO")).estado());
        } finally {
            base.execute("alter table cambio drop constraint falla");
        }
        assertEquals(antes, ficha(institucion).toString());
        assertEquals("PENDIENTE", revisora.pedir("GET", RUTA + "/" + p.get("id").asString()).cuerpo().get("estado").asString());
        assertEquals(200, aprobar(p, Map.of("vigencia", "CONFIRMADO")).estado());
    }

    @Test
    @DisplayName("La propuesta propia: sin representar, representando a otra, a la correcta y un alta")
    void propia() throws Exception {
        String institucion = alta("HORARIO", "Lunes de 9 a 10");
        JsonNode p = enviar(revisora, correccion(institucion, "HORARIO", "Lunes de 9 a 11", null));
        Map<String, Object> decision = Map.of("vigencia", "CONFIRMADO");
        for (String representada : new String[] {null, Numeros.id("6")}) {
            representar(representada);
            Respuesta r = aprobar(p, decision);
            assertEquals(403, r.estado());
            assertEquals("propuesta-propia", r.codigo());
            assertFalse(enLaBandeja(p, "PENDIENTE").get("puedeAprobar").asBoolean());
        }
        representar(institucion);
        assertTrue(enLaBandeja(p, "PENDIENTE").get("puedeAprobar").asBoolean());
        assertEquals(200, aprobar(p, decision).estado());
        JsonNode cambio = historial(institucion).at("/cambios/0");
        assertEquals(cambio.get("autor"), cambio.get("revisor"));

        JsonNode alta = enviar(revisora, cuerpoDeAlta("Propia (ficticia)", "HORARIO", "Lunes"));
        assertEquals("propuesta-propia", aprobar(alta, decision).codigo());
        // Rechazarla sirve para retirarla.
        assertEquals(200, resolver(revisora, alta, "rechazo", Map.of("version", 0, "motivo", "NO_CORRESPONDE")).estado());
    }

    @Test
    @DisplayName("Al rechazar por datos de una persona, lo escrito no queda en ninguna tabla (ADR 14)")
    void borrar() throws Exception {
        String secreto = "Marca" + UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> fuente = Map.of("clase", "DOCUMENTO", "nombre", secreto, "enlace", "https://example.com/" + secreto);
        List<Map<String, Object>> cuerpos = new ArrayList<>();
        for (Map<String, Object> cuerpo : List.of(cuerpoDeAlta(secreto, "HORARIO", secreto),
                correccion(Numeros.id("9"), "CONTACTO", secreto, null), atributo(Numeros.id("9"), "NOMBRE", secreto))) {
            Map<String, Object> con = new HashMap<>(cuerpo);
            con.put("fuente", fuente);
            cuerpos.add(con);
        }
        for (Map<String, Object> cuerpo : cuerpos) {
            JsonNode p = enviar(autora, cuerpo);
            resolver(revisora, p, "pedido-de-datos", Map.of("version", 0, "pedido", secreto));
            Map<String, Object> respuesta = new HashMap<>(cuerpo);
            respuesta.put("respuesta", secreto);
            assertEquals(200, resolver(autora, p, "respuesta", respuesta).estado());
            assertTrue(tablasCon(secreto).contains("propuesta"));
            assertEquals(200, resolver(revisora, p, "rechazo", Map.of("version", 2, "motivo", "DATOS_DE_UNA_PERSONA")).estado());
            assertEquals(List.of(), tablasCon(secreto));
            JsonNode mia = autora.pedir("GET", RUTA + "/mias").cuerpo().at("/propuestas/0");
            assertEquals("BORRADA", mia.get("clase").asString());
            assertEquals("DATOS_DE_UNA_PERSONA", mia.get("motivo").asString());
            assertEquals("BORRADA", enLaBandeja(p, "RECHAZADA").at("/propuesta/clase").asString());
        }
    }

    @Test
    @DisplayName("La bandeja va de la más vieja a la más nueva y trae con qué comparar")
    void bandeja() throws Exception {
        String institucion = alta("TELEFONO", "0230-400-0100");
        JsonNode reemplaza = enviar(autora, correccion(institucion, "TELEFONO", "0230-400-0200",
                dato(institucion, "TELEFONO", "0230-400-0100")));
        JsonNode suma = enviar(autora, correccion(institucion, "TELEFONO", "0230-400-0300", null));
        JsonNode gestion = enviar(autora, atributo(institucion, "GESTION", "PRIVADA"));
        JsonNode repetida = enviar(autora, cuerpoDeAlta("club social EL TREBOL (ficticio)", "HORARIO", "Lunes"));

        assertEquals("0230-400-0100", enLaBandeja(reemplaza, "PENDIENTE").at("/actuales/0/valor").asString());
        assertTrue(enLaBandeja(reemplaza, "PENDIENTE").get("tieneContactos").asBoolean());
        assertEquals(1, enLaBandeja(suma, "PENDIENTE").get("actuales").size());
        assertTrue(enLaBandeja(gestion, "PENDIENTE").get("valorActual").isNull());
        assertEquals(Numeros.id("7"), enLaBandeja(repetida, "PENDIENTE").at("/mismoNombre/0/id").asString());
        assertFalse(enLaBandeja(repetida, "PENDIENTE").get("tieneContactos").asBoolean());

        List<String> fechas = new ArrayList<>();
        revisora.pedir("GET", RUTA).cuerpo().get("propuestas").forEach(p -> fechas.add(p.at("/propuesta/creada").asString()));
        assertEquals(fechas.stream().map(Instant::parse).sorted().toList(),
                fechas.stream().map(Instant::parse).toList());
        assertEquals(400, revisora.pedir("GET", RUTA + "?estado=OTRO").estado());
    }

    /** Crea su propia institución: así ninguna prueba depende de lo que publicó otra. */
    private String alta(String campo, String valor) throws Exception {
        String nombre = "Institución " + UUID.randomUUID() + " (ficticia)";
        JsonNode p = enviar(autora, cuerpoDeAlta(nombre, campo, valor));
        assertEquals(200, aprobar(p, Map.of("vigencia", "POR_CONFIRMAR", "contactoInstitucional", true)).estado());
        for (JsonNode i : revisora.pedir("GET", "/api/v1/instituciones?conPunto=false").cuerpo().get("instituciones")) {
            if (i.get("nombre").asString().equals(nombre)) {
                return i.get("id").asString();
            }
        }
        throw new AssertionError("El alta aprobada no está en el listado");
    }

    private void representar(String institucion) {
        cuentas.modificar(cuentaDeLaRevisora.id(),
                u -> u.conInstitucion(Optional.ofNullable(institucion).map(UUID::fromString)), false);
    }

    private JsonNode enviar(Navegador quien, Map<String, Object> cuerpo) throws Exception {
        Respuesta r = quien.pedir("POST", RUTA, cuerpo);
        assertEquals(201, r.estado(), r.cuerpo().toString());
        return r.cuerpo();
    }

    private Respuesta aprobar(JsonNode propuesta, Map<String, Object> decision) throws Exception {
        Map<String, Object> cuerpo = new HashMap<>(decision);
        cuerpo.put("version", propuesta.get("version").asLong());
        return resolver(revisora, propuesta, "aprobacion", cuerpo);
    }

    private static Respuesta resolver(Navegador quien, JsonNode propuesta, String paso, Map<String, Object> cuerpo)
            throws Exception {
        return quien.pedir("POST", RUTA + "/" + propuesta.get("id").asString() + "/" + paso, cuerpo);
    }

    private JsonNode enLaBandeja(JsonNode propuesta, String estado) throws Exception {
        for (JsonNode p : revisora.pedir("GET", RUTA + "?estado=" + estado).cuerpo().get("propuestas")) {
            if (p.at("/propuesta/id").equals(propuesta.get("id"))) {
                return p;
            }
        }
        throw new AssertionError("No está en la bandeja");
    }

    /** Busca el texto en todas las columnas de todas las tablas. */
    private List<String> tablasCon(String texto) {
        return base.queryForList("select tablename from pg_tables where schemaname = 'public'", String.class).stream()
                .filter(t -> base.queryForObject("select count(*) from \"" + t + "\" t where t::text like ?", Integer.class,
                        "%" + texto + "%") > 0)
                .toList();
    }

    private static List<Respuesta> aLaVez(Callable<Respuesta> una, Callable<Respuesta> otra) throws Exception {
        try (ExecutorService hilos = Executors.newFixedThreadPool(2)) {
            List<Future<Respuesta>> pedidos = hilos.invokeAll(List.of(una, otra));
            return List.of(pedidos.get(0).get(), pedidos.get(1).get());
        }
    }

    private JsonNode historial(String institucion) throws Exception {
        return revisora.pedir("GET", "/api/v1/instituciones/" + institucion + "/historial").cuerpo();
    }

    private JsonNode ficha(String institucion) throws Exception {
        return new Navegador(puerto).pedir("GET", "/api/v1/instituciones/" + institucion).cuerpo();
    }

    private JsonNode dato(String institucion, String campo, String valor) throws Exception {
        for (JsonNode grupo : ficha(institucion).get("datos")) {
            for (JsonNode dato : grupo.get("valores")) {
                if (grupo.get("campo").asString().equals(campo) && dato.get("valor").asString().equals(valor)) {
                    return dato;
                }
            }
        }
        throw new AssertionError("No hay " + campo + " " + valor);
    }

    private static Map<String, Object> cuerpoDeAlta(String nombre, String campo, String valor) {
        return Map.of("clase", "ALTA", "fuente", DOCUMENTO, "alta", Map.of("nombre", nombre, "localidad", "Norte", "tipo", "Salud",
                "datos", List.of(Map.of("campo", campo, "valor", valor))));
    }

    private static Map<String, Object> correccion(String institucion, String campo, String valor, JsonNode reemplazado) {
        Map<String, Object> c = new HashMap<>(Map.of("clase", "DATO", "institucion", institucion, "campo", campo,
                "valor", valor, "fuente", DOCUMENTO));
        if (reemplazado != null) {
            c.put("dato", reemplazado.get("id").asString());
        }
        return c;
    }

    private static Map<String, Object> atributo(String institucion, String atributo, String valor) {
        return Map.of("clase", "ATRIBUTO", "institucion", institucion, "atributo", atributo, "valor", valor, "fuente", DOCUMENTO);
    }

    private static Map<String, Object> aviso(String institucion, JsonNode dato) {
        return Map.of("clase", "AVISO", "institucion", institucion, "dato", dato.get("id").asString());
    }
}
