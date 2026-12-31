package ar.encomunidad.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.web.Navegador.Respuesta;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import tools.jackson.databind.JsonNode;

@PruebaHttp
class PropuestasTest {

    private static final String RUTA = "/api/v1/propuestas";
    private static final Map<String, Object> DOCUMENTO = Map.of("clase", "DOCUMENTO", "nombre", "Guía ficticia", "fecha", "2026");

    @LocalServerPort
    private int puerto;

    @Autowired
    private Cuentas cuentas;

    @Autowired
    private JdbcTemplate base;

    private Navegador autora;

    @BeforeEach
    void ingresar() throws Exception {
        autora = Navegador.con(puerto, Navegador.crear(cuentas, Rol.CONSULTA));
    }

    @Test
    @DisplayName("Una corrección queda pendiente, con su fuente y el valor que reemplaza")
    void correccionDeDato() throws Exception {
        JsonNode telefono = dato("9", "TELEFONO", "CONFIRMADO");
        Respuesta r = enviar(correccion("9", "TELEFONO", "0230-400-0099", telefono));
        assertEquals(201, r.estado());
        assertEquals("PENDIENTE", r.cuerpo().get("estado").asString());
        assertEquals("0230-400-0099", r.cuerpo().get("valor").asString());
        assertEquals(telefono.get("valor"), r.cuerpo().get("anterior"));
        assertEquals("Guía ficticia", r.cuerpo().at("/fuente/nombre").asString());
        assertTrue(r.cuerpo().at("/institucion/nombre").asString().contains("Las Acacias"));
        assertEquals(r.cuerpo(), autora.pedir("GET", RUTA + "/" + r.cuerpo().get("id").asString()).cuerpo());
        assertEquals(r.cuerpo(), autora.pedir("GET", RUTA + "/mias").cuerpo().at("/propuestas/0"));
    }

    @Test
    @DisplayName("Un atributo guarda lo que decía la ficha al enviarla")
    void correccionDeAtributo() throws Exception {
        Respuesta r = enviar(atributo("9", "LOCALIDAD", "Norte"));
        assertEquals("Sur", r.cuerpo().get("anterior").asString());
        Respuesta sinInformar = enviar(atributo("7", "GESTION", "COMUNITARIA"));
        assertEquals(201, sinInformar.estado());
        assertTrue(sinInformar.cuerpo().get("anterior").isNull());
    }

    @Test
    @DisplayName("La fuente de un aviso es el propio aviso, con su fecha. No se repite mientras siga abierto")
    void aviso() throws Exception {
        Map<String, Object> aviso = aviso("9", dato("9", "CORREO", "POR_CONFIRMAR"));
        Respuesta r = enviar(aviso);
        assertEquals(201, r.estado());
        assertEquals("CORREO", r.cuerpo().get("campo").asString());
        assertEquals("Aviso de una persona usuaria", r.cuerpo().at("/fuente/nombre").asString());
        assertTrue(r.cuerpo().at("/fuente/fecha").asString().matches("\\d{4}-\\d{2}-\\d{2}"));

        Respuesta repetido = enviar(aviso);
        assertEquals(409, repetido.estado());
        assertEquals("aviso-repetido", repetido.codigo());
        Navegador otra = Navegador.con(puerto, Navegador.crear(cuentas, Rol.CONSULTA));
        assertEquals(201, otra.pedir("POST", RUTA, aviso).estado());
    }

    @Test
    @DisplayName("Un alta se guarda completa, sin pedir coordenadas")
    void alta() throws Exception {
        Respuesta r = enviar(alta(Map.of("nombre", "Merendero Nuevo (ficticio)", "localidad", "Norte", "tipo", "Salud",
                "direccion", "Calle Ficticia 1", "datos", List.of(Map.of("campo", "TELEFONO", "valor", "0230-400-0100")))));
        assertEquals(201, r.estado());
        assertTrue(r.cuerpo().get("institucion").isNull());
        assertEquals("Merendero Nuevo (ficticio)", r.cuerpo().at("/alta/nombre").asString());
        assertEquals("0230-400-0100", r.cuerpo().at("/alta/datos/0/valor").asString());
    }

    @Test
    @DisplayName("Enviar no cambia el directorio")
    void noPublica() throws Exception {
        String listado = new Navegador(puerto).pedir("GET", "/api/v1/instituciones").cuerpo().toString();
        String ficha = ficha("6").toString();
        assertEquals(201, enviar(correccion("6", "HORARIO", "Sábados de 9 a 12", null)).estado());
        assertEquals(201, enviar(atributo("6", "NOMBRE", "Otro nombre (ficticio)")).estado());
        assertEquals(201, enviar(aviso("6", dato("6", "CORREO", "POR_CONFIRMAR"))).estado());
        assertEquals(201, enviar(alta(Map.of("nombre", "Alta pendiente (ficticia)", "localidad", "Norte", "tipo", "Salud"))).estado());
        assertEquals(listado, new Navegador(puerto).pedir("GET", "/api/v1/instituciones").cuerpo().toString());
        assertEquals(ficha, ficha("6").toString());
    }

    @Test
    @DisplayName("Rechaza lo que no corresponde a la ficha, y no guarda nada")
    void invalidas() throws Exception {
        JsonNode ajeno = dato("6", "CORREO", "POR_CONFIRMAR");
        JsonNode propio = dato("9", "TELEFONO", "CONFIRMADO");
        JsonNode descartado = dato("9", "TELEFONO", "DESCARTADO");
        Map<String, Object> sinFuente = new HashMap<>(correccion("9", "TELEFONO", "107", null));
        sinFuente.remove("fuente");
        Map<String, Object> altaConInstitucion = new HashMap<>(alta(Map.of("nombre", "X", "localidad", "Norte", "tipo", "Salud")));
        altaConInstitucion.put("institucion", Numeros.id("9"));
        List<Map<String, Object>> casos = List.of(
                aviso("9", ajeno),
                correccion("9", "CORREO", "nuevo@example.com", ajeno),
                correccion("9", "CORREO", "nuevo@example.com", propio),
                correccion("9", "TELEFONO", propio.get("valor").asString(), null),
                correccion("9", "REVISION", "algo", null),
                sinFuente,
                atributo("9", "LOCALIDAD", "Oeste"),
                atributo("9", "TIPO", "Inventado"),
                atributo("9", "GESTION", "OTRA"),
                atributo("9", "LOCALIDAD", "Sur"),
                alta(Map.of("nombre", "X", "localidad", "Oeste", "tipo", "Salud")),
                alta(Map.of("nombre", "X", "localidad", "Norte", "tipo", "Inventado")),
                alta(Map.of("nombre", "X", "localidad", "Norte")),
                alta(Map.of("nombre", "X", "localidad", "Norte", "tipo", "Salud", "datos",
                        List.of(Map.of("campo", "HORARIO", "valor", "a"), Map.of("campo", "HORARIO", "valor", "b")))),
                altaConInstitucion,
                Map.of("clase", "COBERTURA", "institucion", Numeros.id("0"), "fuente", DOCUMENTO),
                cobertura("0", Map.of("localidades", List.of(), "retira", false)),
                cobertura("0", Map.of("funcion", "inventada", "retira", false)),
                cobertura("0", Map.of("funcion", "servicio-local", "localidades", List.of("Oeste"))),
                cobertura("0", Map.of("funcion", "servicio-local", "localidades", List.of(" "))),
                // No la cumple, así que no se puede retirar. La otra ya la cumple, sin territorio informado.
                cobertura("0", Map.of("funcion", "servicio-local", "retira", true)),
                cobertura("0", Map.of("funcion", "ninez", "localidades", List.of())),
                cobertura("0", Map.of("funcion", "ninez", "localidades", List.of("Norte"), "retira", true)),
                alta(Map.of("nombre", "X", "localidad", "Norte", "tipo", "Salud", "cobertura", Map.of("funcion", "inventada"))),
                Map.of("clase", "DATO", "institucion", UUID.randomUUID().toString(), "campo", "TELEFONO", "valor", "107", "fuente", DOCUMENTO),
                Map.of());
        for (Map<String, Object> caso : casos) {
            Respuesta r = enviar(caso);
            assertEquals(400, r.estado(), caso.toString());
            assertEquals("dato-invalido", r.codigo(), caso.toString());
        }
        assertEquals("dato-modificado", enviar(aviso("9", descartado)).codigo());
        assertEquals("pedido-invalido", enviar(Map.of("clase", "BORRAR")).codigo());
        assertEquals(0, autora.pedir("GET", RUTA + "/mias").cuerpo().get("propuestas").size());
    }

    @Test
    @DisplayName("Una propuesta ajena responde igual que una inexistente. Quien revisa la ve, pero no la responde")
    void ajena() throws Exception {
        String id = enviar(correccion("9", "HORARIO", "Lunes de 9 a 10", null)).cuerpo().get("id").asString();
        pedirDatos(id);
        Navegador otra = Navegador.con(puerto, Navegador.crear(cuentas, Rol.CONSULTA));
        Respuesta inexistente = otra.pedir("GET", RUTA + "/" + UUID.randomUUID());
        Respuesta ajena = otra.pedir("GET", RUTA + "/" + id);
        assertEquals(404, ajena.estado());
        assertEquals(sinRuta(inexistente), sinRuta(ajena));
        assertEquals(0, otra.pedir("GET", RUTA + "/mias").cuerpo().get("propuestas").size());

        Navegador revisora = Navegador.con(puerto, Navegador.crear(cuentas, Rol.REVISION));
        assertEquals(200, revisora.pedir("GET", RUTA + "/" + id).estado());
        for (Navegador n : List.of(otra, revisora)) {
            assertEquals("propuesta-inexistente", n.pedir("POST", RUTA + "/" + id + "/respuesta",
                    correccion("9", "HORARIO", "Martes de 9 a 10", null)).codigo());
        }
    }

    @Test
    @DisplayName("Con datos pedidos, quien la envió la corrige y vuelve a quedar pendiente")
    void responder() throws Exception {
        String id = enviar(correccion("9", "HORARIO", "Lunes de 9 a 10", null)).cuerpo().get("id").asString();
        String ruta = RUTA + "/" + id + "/respuesta";
        Map<String, Object> corregida = new HashMap<>(correccion("9", "HORARIO", "Lunes de 9 a 11", null));
        corregida.put("respuesta", "Lo dice en la página 3.");
        assertEquals("sin-datos-pedidos", autora.pedir("POST", ruta, corregida).codigo());

        pedirDatos(id);
        assertEquals("¿En qué página?", autora.pedir("GET", RUTA + "/" + id).cuerpo().get("pedido").asString());
        assertEquals("dato-invalido", autora.pedir("POST", ruta, correccion("9", "TELEFONO", "107", null)).codigo());
        assertEquals("dato-invalido", autora.pedir("POST", ruta, correccion("9", "HORARIO", "Lunes de 9 a 10", null)).codigo());

        Respuesta r = autora.pedir("POST", ruta, corregida);
        assertEquals(200, r.estado());
        assertEquals("PENDIENTE", r.cuerpo().get("estado").asString());
        assertEquals("Lunes de 9 a 11", r.cuerpo().get("valor").asString());
        assertEquals("Lo dice en la página 3.", r.cuerpo().get("respuesta").asString());
        assertEquals(r.cuerpo(), autora.pedir("GET", RUTA + "/" + id).cuerpo());
    }

    @Test
    @DisplayName("Con datos pedidos se corrige el territorio de una función, no la función ni si se retira")
    void responderCobertura() throws Exception {
        String id = enviar(cobertura("0", Map.of("funcion", "ninez", "localidades", List.of("Norte")))).cuerpo()
                .get("id").asString();
        pedirDatos(id);
        for (Map<String, Object> otroTema : List.<Map<String, Object>>of(Map.of("funcion", "cultura", "localidades", List.of("Norte")),
                Map.of("funcion", "ninez", "retira", true))) {
            assertEquals("dato-invalido",
                    autora.pedir("POST", RUTA + "/" + id + "/respuesta", cobertura("0", otroTema)).codigo());
        }
        Respuesta r = autora.pedir("POST", RUTA + "/" + id + "/respuesta",
                cobertura("0", Map.of("funcion", "ninez", "localidades", List.of("Sur", "Centro"))));
        assertEquals(200, r.estado());
        assertEquals("[\"Centro\",\"Sur\"]", r.cuerpo().at("/cobertura/localidades").toString());
        assertEquals("Niñez: territorio sin informar", r.cuerpo().get("anterior").asString());
    }

    @Test
    @DisplayName("Un alta con datos pedidos puede sumar y quitar datos")
    void responderAlta() throws Exception {
        String id = enviar(alta(Map.of("nombre", "X (ficticia)", "localidad", "Norte", "tipo", "Salud",
                "datos", List.of(Map.of("campo", "TELEFONO", "valor", "107"))))).cuerpo().get("id").asString();
        pedirDatos(id);
        Respuesta r = autora.pedir("POST", RUTA + "/" + id + "/respuesta", alta(Map.of("nombre", "X (ficticia)",
                "localidad", "Sur", "tipo", "Salud", "datos", List.of(Map.of("campo", "HORARIO", "valor", "Lunes de 9 a 10")))));
        assertEquals(200, r.estado());
        JsonNode guardada = autora.pedir("GET", RUTA + "/" + id).cuerpo().get("alta");
        assertEquals("Sur", guardada.get("localidad").asString());
        assertEquals(1, guardada.get("datos").size());
        assertEquals("HORARIO", guardada.at("/datos/0/campo").asString());
    }

    @Test
    @DisplayName("De dos respuestas simultáneas queda una sola, y de dos avisos iguales también")
    void simultaneas() throws Exception {
        String id = enviar(correccion("9", "HORARIO", "Lunes de 9 a 10", null)).cuerpo().get("id").asString();
        pedirDatos(id);
        List<Respuesta> respuestas = aLaVez(
                () -> autora.pedir("POST", RUTA + "/" + id + "/respuesta", correccion("9", "HORARIO", "Lunes de 9 a 11", null)),
                () -> autora.pedir("POST", RUTA + "/" + id + "/respuesta", correccion("9", "HORARIO", "Lunes de 9 a 12", null)));
        assertEquals(List.of(200, 409), respuestas.stream().map(Respuesta::estado).sorted().toList());
        assertEquals(1, base.queryForObject("select version from propuesta where id = ?::uuid", Long.class, id));

        Map<String, Object> aviso = aviso("9", dato("9", "CORREO", "POR_CONFIRMAR"));
        List<Respuesta> avisos = aLaVez(() -> enviar(aviso), () -> enviar(aviso));
        assertEquals(List.of(201, 409), avisos.stream().map(Respuesta::estado).sorted().toList());
    }

    private static List<Respuesta> aLaVez(Callable<Respuesta> una, Callable<Respuesta> otra) throws Exception {
        try (ExecutorService hilos = Executors.newFixedThreadPool(2)) {
            List<Future<Respuesta>> pedidos = hilos.invokeAll(List.of(una, otra));
            return List.of(pedidos.get(0).get(), pedidos.get(1).get());
        }
    }

    /** Lo que va a hacer quien revisa. */
    private void pedirDatos(String id) {
        base.update("update propuesta set estado = 'CON_DATOS_PEDIDOS', pedido = '¿En qué página?' where id = ?::uuid", id);
    }

    private Respuesta enviar(Map<String, Object> propuesta) throws Exception {
        return autora.pedir("POST", RUTA, propuesta);
    }

    private static String sinRuta(Respuesta r) {
        assertFalse(r.cuerpo().isEmpty());
        return r.estado() + r.codigo() + r.cuerpo().get("title") + r.cuerpo().get("detail");
    }

    private JsonNode ficha(String numero) throws Exception {
        return new Navegador(puerto).pedir("GET", "/api/v1/instituciones/" + Numeros.id(numero)).cuerpo();
    }

    private JsonNode dato(String numero, String campo, String estado) throws Exception {
        for (JsonNode grupo : ficha(numero).get("datos")) {
            for (JsonNode dato : grupo.get("valores")) {
                if (grupo.get("campo").asString().equals(campo) && dato.at("/vigencia/estado").asString().equals(estado)) {
                    return dato;
                }
            }
        }
        throw new AssertionError("No hay " + campo + " " + estado);
    }

    private static Map<String, Object> correccion(String numero, String campo, String valor, JsonNode reemplazado) {
        Map<String, Object> c = new HashMap<>(Map.of("clase", "DATO", "institucion", Numeros.id(numero), "campo", campo,
                "valor", valor, "fuente", DOCUMENTO));
        if (reemplazado != null) {
            c.put("dato", reemplazado.get("id").asString());
        }
        return c;
    }

    private static Map<String, Object> atributo(String numero, String atributo, String valor) {
        return Map.of("clase", "ATRIBUTO", "institucion", Numeros.id(numero), "atributo", atributo, "valor", valor, "fuente", DOCUMENTO);
    }

    private static Map<String, Object> cobertura(String numero, Map<String, Object> cobertura) {
        return Map.of("clase", "COBERTURA", "institucion", Numeros.id(numero), "cobertura", cobertura, "fuente", DOCUMENTO);
    }

    private static Map<String, Object> aviso(String numero, JsonNode dato) {
        return Map.of("clase", "AVISO", "institucion", Numeros.id(numero), "dato", dato.get("id").asString());
    }

    private static Map<String, Object> alta(Map<String, Object> alta) {
        return Map.of("clase", "ALTA", "alta", alta, "fuente", DOCUMENTO);
    }
}
