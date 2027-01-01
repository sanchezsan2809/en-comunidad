package ar.encomunidad.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.BaseDePrueba;
import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.web.Navegador.Respuesta;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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

/** RF-38: mantener los recorridos por HTTP. Cada prueba usa una situación ficticia, que empieza con un borrador. */
@PruebaHttp
@ExtendWith(OutputCaptureExtension.class)
class EdicionDeRecorridosTest {

    private static final String RUTA = "/api/v1/recorridos/versiones";
    private static final String HOY = LocalDate.now().minusDays(1).toString();

    @LocalServerPort
    private int puerto;

    @Autowired
    private Cuentas cuentas;

    @Autowired
    private JdbcTemplate base;

    private Usuario cuenta;
    private Navegador administracion;
    private String primera;

    @BeforeEach
    void preparar() throws Exception {
        cuenta = Navegador.crear(cuentas, Rol.ADMINISTRACION);
        administracion = Navegador.con(puerto, cuenta);
        primera = UUID.randomUUID().toString();
        base.execute("""
                insert into situacion values ('ficticia', 'Situación ficticia');
                insert into recorrido (id, situacion, version, estado, fuente_nombre) values ('ID', 'ficticia', 1, 'BORRADOR', 'Guía ficticia');
                insert into paso (id, recorrido, orden, accion, pagina) values
                    (gen_random_uuid(), 'ID', 1, 'Escuchar', 10), (gen_random_uuid(), 'ID', 2, 'Avisar', 11);
                insert into recorrido_cuidado values ('ID', 1, 'Reservar la identidad', 12)""".replace("ID", primera));
    }

    /** Lo publicado no se borra: hay que apagar por un momento las reglas de la base. */
    @AfterEach
    void limpiar() {
        base.execute("""
                set session_replication_role = replica;
                delete from cambio_de_recorrido;
                delete from paso_tener_a_mano where paso in
                    (select p.id from paso p join recorrido r on r.id = p.recorrido where r.situacion = 'ficticia');
                delete from paso where recorrido in (select id from recorrido where situacion = 'ficticia');
                delete from recorrido_cuidado where recorrido in (select id from recorrido where situacion = 'ficticia');
                delete from recorrido where situacion = 'ficticia';
                delete from situacion where codigo = 'ficticia';
                set session_replication_role = default""");
    }

    @Test
    @DisplayName("Un borrador se edita entero: los pasos se corrigen, se mueven, se suman y se quitan")
    void editar() throws Exception {
        JsonNode antes = detalle(primera);
        String clave = antes.at("/pasos/1/clave").asString();
        Map<String, Object> movido = paso("  Avisar   a conducción ", 13);
        movido.put("clave", clave);
        movido.put("condicion", condicion("MENOR_DE_18", "ESTATAL", true));
        movido.put("destino", "servicio-local");
        movido.put("tenerAMano", List.of("Edad", "Con quién cuenta"));
        Map<String, Object> borrador = borrador(1, movido, paso("Nuevo", 14));
        borrador.put("fuente", Map.of("nombre", "Guía nueva", "enlace", "https://example.com/guia", "fecha", "2026"));
        Respuesta r = administracion.pedir("PUT", RUTA + "/" + primera, borrador);
        assertEquals(200, r.estado(), r.cuerpo().toString());
        JsonNode guardado = detalle(primera);
        assertEquals(guardado, r.cuerpo());
        assertEquals(2, guardado.get("edicion").asInt());
        assertEquals("Guía nueva", guardado.at("/fuente/nombre").asString());
        assertEquals("2026", guardado.at("/fuente/fecha").asString());
        assertEquals(clave, guardado.at("/pasos/0/clave").asString());
        assertEquals("Avisar a conducción", guardado.at("/pasos/0/accion").asString());
        assertEquals("servicio-local", guardado.at("/pasos/0/destino/codigo").asString());
        assertEquals("ESTATAL", guardado.at("/pasos/0/condicion/gestion").asString());
        assertEquals("Con quién cuenta", guardado.at("/pasos/0/tenerAMano/1").asString());
        assertEquals("Nuevo", guardado.at("/pasos/1/accion").asString());
        assertEquals(2, guardado.get("pasos").size());
        assertEquals(1, guardado.get("cuidados").size());

        // La edición vieja ya no sirve: pisaría lo anterior.
        Respuesta vencida = administracion.pedir("PUT", RUTA + "/" + primera, borrador(1, paso("Otro", 1)));
        assertEquals("edicion-vencida", vencida.codigo());
        assertEquals(409, vencida.estado());
        assertEquals(guardado, detalle(primera));
        assertEquals(200, administracion.pedir("PUT", RUTA + "/" + primera, borrador(2, paso("Otro", 1))).estado());
    }

    @Test
    @DisplayName("Publicar una versión retira la anterior, la ve cualquiera y queda quién hizo cada cosa")
    void publicar() throws Exception {
        assertEquals(List.of(), publicas());
        JsonNode publicada = publicar(primera, 1, null).cuerpo();
        assertEquals("PUBLICADO", publicada.at("/version/situacion/estado").asString());
        assertEquals("Coordinación (ficticia)", publicada.at("/version/validadoPor").asString());
        assertEquals(List.of("ficticia 1"), publicas());

        JsonNode copia = crear(primera);
        String segunda = copia.at("/version/id").asString();
        assertEquals(2, copia.at("/version/situacion/version").asInt());
        assertEquals("BORRADOR", copia.at("/version/situacion/estado").asString());
        assertTrue(copia.at("/version/validadoPor").isNull());
        assertEquals(publicada.get("pasos"), copia.get("pasos"), "con las mismas claves");
        assertEquals(primera, copia.get("publicada").asString());
        assertEquals(List.of("ficticia 1"), publicas());

        JsonNode nueva = publicar(segunda, 1, primera).cuerpo();
        assertEquals(List.of("ficticia 2"), publicas());
        assertEquals(List.of("PUBLICACION", "CREACION"), ques(nueva));
        assertEquals(cuenta.correo(), nueva.at("/cambios/0/usuario").asString());
        JsonNode anterior = detalle(primera);
        assertEquals("RETIRADO", anterior.at("/version/situacion/estado").asString());
        assertEquals("Coordinación (ficticia)", anterior.at("/version/validadoPor").asString());
        assertEquals(List.of("RETIRO", "PUBLICACION"), ques(anterior));

        JsonNode retirada = administracion.pedir("POST", RUTA + "/" + segunda + "/retiro").cuerpo();
        assertEquals("RETIRADO", retirada.at("/version/situacion/estado").asString());
        assertEquals(List.of(), publicas());
        assertEquals("no-esta-publicado", administracion.pedir("POST", RUTA + "/" + segunda + "/retiro").codigo());
        // Una retirada también sirve de punto de partida.
        assertEquals(3, crear(segunda).at("/version/situacion/version").asInt());
    }

    @Test
    @DisplayName("Lo que se publicó no se edita ni se vuelve a publicar, y un borrador anterior no reemplaza a uno más nuevo")
    void inmutable() throws Exception {
        String segunda = crear(primera).at("/version/id").asString();
        assertTrue(detalle(primera).get("sePuedePublicar").asBoolean());
        assertEquals(200, publicar(segunda, 1, null).estado());
        assertEquals("no-es-borrador", administracion.pedir("PUT", RUTA + "/" + segunda, borrador(1, paso("Otro", 1))).codigo());
        assertEquals("no-es-borrador", publicar(segunda, 1, segunda).codigo());
        assertFalse(detalle(primera).get("sePuedePublicar").asBoolean());
        assertEquals("borrador-anterior", publicar(primera, 1, segunda).codigo());
        assertEquals("no-esta-publicado", administracion.pedir("POST", RUTA + "/" + primera + "/retiro").codigo());
        administracion.pedir("POST", RUTA + "/" + segunda + "/retiro");
        assertEquals("borrador-anterior", publicar(primera, 1, null).codigo());
        assertEquals("no-es-borrador", publicar(segunda, 1, null).codigo());
    }

    @Test
    @DisplayName("No se publica si el borrador o la versión publicada cambiaron después de revisarlos")
    void vencido() throws Exception {
        administracion.pedir("PUT", RUTA + "/" + primera, borrador(1, paso("Otro", 1)));
        assertEquals("edicion-vencida", publicar(primera, 1, null).codigo());
        assertEquals("publicacion-vencida", publicar(primera, 2, UUID.randomUUID().toString()).codigo());
        assertEquals(200, publicar(primera, 2, null).estado());
        String segunda = crear(primera).at("/version/id").asString();
        assertEquals("publicacion-vencida", publicar(segunda, 1, null).codigo());
        assertEquals(List.of("ficticia 1"), publicas());
    }

    @Test
    @DisplayName("Si dos personas publican a la vez, una recibe un conflicto. Si dos guardan a la vez, también")
    void simultaneas() throws Exception {
        Navegador otra = Navegador.con(puerto, Navegador.crear(cuentas, Rol.ADMINISTRACION));
        try (ExecutorService hilos = Executors.newFixedThreadPool(2)) {
            String publicada = null;
            String desde = primera;
            for (int vuelta = 0; vuelta < 5; vuelta++) {
                String una = crear(desde).at("/version/id").asString();
                String dos = crear(desde).at("/version/id").asString();
                String antes = publicada;
                assertEquals(List.of(200, 409), estados(hilos,
                        () -> administracion.pedir("PUT", RUTA + "/" + una, borrador(1, paso("Una", 1))),
                        () -> otra.pedir("PUT", RUTA + "/" + una, borrador(1, paso("Otra", 1)))));
                assertEquals(List.of(200, 409), estados(hilos,
                        () -> administracion.pedir("POST", RUTA + "/" + una + "/publicacion", publicacion(2, antes)),
                        () -> otra.pedir("POST", RUTA + "/" + dos + "/publicacion", publicacion(1, antes))));
                publicada = base.queryForObject(
                        "select id from recorrido where situacion = 'ficticia' and estado = 'PUBLICADO'", String.class);
                desde = publicada;
            }
        }
    }

    @Test
    @DisplayName("Si publicar falla, la anterior sigue publicada")
    void todoONada() throws Exception {
        publicar(primera, 1, null);
        String segunda = crear(primera).at("/version/id").asString();
        base.execute("""
                create function fallar() returns trigger language plpgsql as 'begin raise exception ''falla''; end';
                create trigger falla before insert on cambio_de_recorrido for each row when (new.que = 'PUBLICACION')
                    execute function fallar()""");
        try {
            assertEquals(500, publicar(segunda, 1, primera).estado());
        } finally {
            base.execute("drop trigger falla on cambio_de_recorrido; drop function fallar()");
        }
        assertEquals(List.of("ficticia 1"), publicas());
        assertEquals("BORRADOR", detalle(segunda).at("/version/situacion/estado").asString());
    }

    @Test
    @DisplayName("Dice qué cambió entre dos versiones, y no compara las de situaciones distintas")
    void diferencias() throws Exception {
        String segunda = crear(primera).at("/version/id").asString();
        JsonNode pasos = detalle(segunda).get("pasos");
        Map<String, Object> corregido = paso("Escuchar con respeto", 10);
        corregido.put("clave", pasos.at("/0/clave").asString());
        administracion.pedir("PUT", RUTA + "/" + segunda, borrador(1, corregido, paso("Nuevo", 9)));
        JsonNode d = administracion.pedir("GET", RUTA + "/" + segunda + "/diferencias?con=" + primera).cuerpo();
        assertEquals(List.of("[\"CAMBIADO\"]", "[\"NUEVO\"]", "[\"QUITADO\"]"),
                StreamSupport.stream(d.get("pasos").spliterator(), false).map(p -> p.get("que").toString()).toList());
        assertEquals("Escuchar", d.at("/pasos/0/antes/accion").asString());
        assertEquals("Escuchar con respeto", d.at("/pasos/0/despues/accion").asString());
        assertTrue(d.at("/pasos/1/antes").isNull());
        assertEquals("Avisar", d.at("/pasos/2/antes/accion").asString());
        assertTrue(d.get("fuente").isNull());

        String ajena = base.queryForObject("select id from recorrido where situacion <> 'ficticia' limit 1", String.class);
        assertEquals("dato-invalido", administracion.pedir("GET", RUTA + "/" + segunda + "/diferencias?con=" + ajena).codigo());
        String inexistente = UUID.randomUUID().toString();
        assertEquals("version-inexistente",
                administracion.pedir("GET", RUTA + "/" + segunda + "/diferencias?con=" + inexistente).codigo());
        assertEquals("version-inexistente", administracion.pedir("GET", RUTA + "/" + inexistente).codigo());
        assertEquals("version-inexistente", administracion.pedir("POST", RUTA, Map.of("desde", inexistente)).codigo());
        assertEquals("version-inexistente", administracion.pedir("POST", RUTA + "/" + inexistente + "/retiro").codigo());
        assertEquals("dato-invalido", administracion.pedir("POST", RUTA, Map.of()).codigo());
    }

    @Test
    @DisplayName("Lo que no es válido dice en qué paso está, y no se repite en el error ni en los registros")
    void invalidos(CapturedOutput salida) throws Exception {
        String secreto = "Zutanez";
        Map<String, Object> sinFuncion = paso(secreto, 1);
        sinFuncion.put("destino", secreto);
        Map<String, Object> conBlanco = paso(secreto, 1);
        conBlanco.put("tenerAMano", List.of(" "));
        Map<String, Object> repetido = paso(secreto, 1);
        repetido.put("clave", UUID.randomUUID().toString());
        Map<String, Object> sinFuente = borrador(1, paso(secreto, 1));
        sinFuente.put("fuente", Map.of("nombre", " "));
        Map<String, Object> enlaceMalo = borrador(1, paso(secreto, 1));
        enlaceMalo.put("fuente", Map.of("nombre", secreto, "enlace", "javascript:" + secreto));
        Map<String, Object> fechaMala = borrador(1, paso(secreto, 1));
        fechaMala.put("fuente", Map.of("nombre", secreto, "fecha", secreto));
        Map<String, Object> sinEdicion = borrador(1, paso(secreto, 1));
        sinEdicion.remove("edicion");
        Map<String, Object> cuidadoMalo = borrador(1, paso(secreto, 1));
        cuidadoMalo.put("cuidados", List.of(Map.of("texto", secreto, "pagina", 0)));
        Map<Map<String, Object>, String> casos = Map.ofEntries(
                Map.entry(borrador(1), "al menos un paso"),
                Map.entry(borrador(1, paso("Bien", 1), paso(secreto, null)), "Paso 2: falta la página"),
                Map.entry(borrador(1, paso(" ", 1)), "Paso 1: falta la acción"),
                Map.entry(borrador(1, paso(secreto.repeat(200), 1)), "Paso 1: es demasiado largo"),
                Map.entry(borrador(1, sinFuncion), "Paso 1: la función"),
                Map.entry(borrador(1, conBlanco), "Paso 1: falta qué tener a mano"),
                Map.entry(borrador(1, repetido, repetido), "paso repetido"),
                Map.entry(sinFuente, "Fuente: falta el nombre"),
                Map.entry(enlaceMalo, "Fuente: el enlace"),
                Map.entry(fechaMala, "Fuente: la fecha"),
                Map.entry(sinEdicion, "Falta la edición"),
                Map.entry(cuidadoMalo, "Cuidado 1: falta la página"));
        for (Map.Entry<Map<String, Object>, String> caso : casos.entrySet()) {
            Respuesta r = administracion.pedir("PUT", RUTA + "/" + primera, caso.getKey());
            assertEquals("dato-invalido", r.codigo(), caso.getValue());
            assertTrue(r.cuerpo().get("detail").asString().contains(caso.getValue()), r.cuerpo().toString());
            assertFalse(r.cuerpo().toString().contains(secreto));
        }
        Respuesta edad = administracion.pedir("PUT", RUTA + "/" + primera,
                borrador(1, conCondicion(paso(secreto, 1), Map.of("edad", secreto))));
        assertEquals(400, edad.estado());
        assertFalse(edad.cuerpo().toString().contains(secreto));

        Map<String, Object> sinCargo = publicacion(1, null);
        sinCargo.put("cargo", " ");
        Map<String, Object> futura = publicacion(1, null);
        futura.put("fecha", LocalDate.now().plusDays(2).toString());
        Map<String, Object> sinConfirmar = publicacion(1, null);
        sinConfirmar.put("cargo", secreto);
        sinConfirmar.remove("sinDatosDePersonas");
        for (Map<String, Object> mala : List.of(sinCargo, futura, sinConfirmar)) {
            Respuesta r = administracion.pedir("POST", RUTA + "/" + primera + "/publicacion", mala);
            assertEquals("dato-invalido", r.codigo());
            assertFalse(r.cuerpo().toString().contains(secreto));
        }
        assertEquals(1, detalle(primera).get("edicion").asInt(), "no cambió nada");

        // Aunque falle la base.
        base.execute("alter table recorrido_cuidado rename to cuidado_de_prueba");
        try {
            assertEquals(500, administracion.pedir("PUT", RUTA + "/" + primera, borrador(1, paso(secreto, 1))).estado());
        } finally {
            base.execute("alter table cuidado_de_prueba rename to recorrido_cuidado");
        }
        for (String registro : List.of(salida.getAll(), BaseDePrueba.registros())) {
            assertFalse(registro.contains(secreto));
        }
    }

    private List<String> publicas() throws Exception {
        JsonNode situaciones = new Navegador(puerto).pedir("GET", "/api/v1/recorridos/situaciones").cuerpo().get("situaciones");
        return StreamSupport.stream(situaciones.spliterator(), false)
                .map(s -> s.get("codigo").asString() + " " + s.get("version").asInt()).toList();
    }

    private JsonNode detalle(String id) throws Exception {
        Respuesta r = administracion.pedir("GET", RUTA + "/" + id);
        assertEquals(200, r.estado());
        return r.cuerpo();
    }

    private JsonNode crear(String desde) throws Exception {
        Respuesta r = administracion.pedir("POST", RUTA, Map.of("desde", desde));
        assertEquals(201, r.estado());
        assertNotEquals(desde, r.cuerpo().at("/version/id").asString());
        return r.cuerpo();
    }

    private Respuesta publicar(String id, int edicion, String publicada) throws Exception {
        return administracion.pedir("POST", RUTA + "/" + id + "/publicacion", publicacion(edicion, publicada));
    }

    private static Map<String, Object> publicacion(int edicion, String publicada) {
        Map<String, Object> p = new HashMap<>(Map.of("edicion", edicion, "cargo", "Coordinación (ficticia)", "fecha", HOY,
                "sinDatosDePersonas", true));
        if (publicada != null) {
            p.put("publicada", publicada);
        }
        return p;
    }

    private static List<String> ques(JsonNode detalle) {
        return StreamSupport.stream(detalle.get("cambios").spliterator(), false).map(c -> c.get("que").asString()).toList();
    }

    @SafeVarargs
    private static List<Integer> estados(ExecutorService hilos, Callable<Respuesta>... pedidos) throws Exception {
        List<Integer> estados = new ArrayList<>();
        for (Future<Respuesta> f : hilos.invokeAll(List.of(pedidos))) {
            estados.add(f.get().estado());
        }
        return estados.stream().sorted().toList();
    }

    @SafeVarargs
    private static Map<String, Object> borrador(int edicion, Map<String, Object>... pasos) {
        return new HashMap<>(Map.of("edicion", edicion, "fuente", Map.of("nombre", "Guía ficticia"),
                "pasos", Arrays.asList(pasos), "cuidados", List.of(Map.of("texto", "Reservar la identidad", "pagina", 12))));
    }

    private static Map<String, Object> paso(String accion, Integer pagina) {
        Map<String, Object> paso = new HashMap<>();
        paso.put("accion", accion);
        paso.put("pagina", pagina);
        return paso;
    }

    private static Map<String, Object> conCondicion(Map<String, Object> paso, Map<String, Object> condicion) {
        paso.put("condicion", condicion);
        return paso;
    }

    private static Map<String, Object> condicion(String edad, String gestion, boolean equipo) {
        return Map.of("edad", edad, "gestion", gestion, "conEquipoDeOrientacion", equipo);
    }
}
