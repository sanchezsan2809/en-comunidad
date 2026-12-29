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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

@PruebaHttp
class SesionTest {

    @LocalServerPort
    private int puerto;

    @Autowired
    private Cuentas cuentas;

    @Autowired
    private JdbcTemplate base;

    @Test
    @DisplayName("Se ingresa, se sabe quién ingresó y se sale")
    void ingresarYSalir() throws Exception {
        Usuario usuario = Navegador.crear(cuentas, Rol.REVISION);
        Navegador navegador = new Navegador(puerto);
        Respuesta antes = navegador.pedir("GET", "/api/v1/sesion");
        assertEquals(200, antes.estado());
        assertTrue(antes.cuerpo().get("usuario").isNull());

        Respuesta ingreso = navegador.ingresar(" " + usuario.correo().toUpperCase() + " ", Navegador.CLAVE);
        assertEquals(200, ingreso.estado());
        assertEquals("REVISION", ingreso.cuerpo().at("/usuario/rol").asString());
        assertEquals(ingreso.cuerpo(), navegador.pedir("GET", "/api/v1/sesion").cuerpo());

        assertEquals(204, navegador.pedir("DELETE", "/api/v1/sesion").estado());
        assertFalse(navegador.cookies.containsKey("sesion"));
        assertTrue(navegador.pedir("GET", "/api/v1/sesion").cuerpo().get("usuario").isNull());
    }

    @Test
    @DisplayName("La cookie no se puede leer desde la página ni mandar desde otro sitio, y la sesión guarda solo el id")
    void cookie() throws Exception {
        Usuario usuario = Navegador.crear(cuentas, Rol.CONSULTA);
        Respuesta r = new Navegador(puerto).ingresar(usuario.correo(), Navegador.CLAVE);
        List<String> cookies = r.cookies();
        String sesion = cookies.stream().filter(c -> c.startsWith("sesion=")).findFirst().orElseThrow();
        assertTrue(sesion.contains("HttpOnly") && sesion.contains("SameSite=Strict") && sesion.contains("Secure"), "atributos");
        String csrf = cookies.stream().filter(c -> c.startsWith("XSRF-TOKEN=")).findFirst().orElseThrow();
        assertTrue(!csrf.contains("HttpOnly") && csrf.contains("SameSite=Strict") && csrf.contains("Secure"), "atributos");
        assertEquals(1, base.queryForObject("""
                select count(*) from spring_session_attributes a join spring_session s on s.primary_id = a.session_primary_id
                where s.principal_name = ?""", Integer.class, usuario.id().toString()));
        assertEquals(7200, base.queryForObject("select max_inactive_interval from spring_session where principal_name = ?",
                Integer.class, usuario.id().toString()));
    }

    @Test
    @DisplayName("El identificador cambia al ingresar, y el anterior deja de servir")
    void identificadorNuevo() throws Exception {
        Navegador navegador = Navegador.con(puerto, Navegador.crear(cuentas, Rol.CONSULTA));
        Navegador anterior = new Navegador(puerto);
        anterior.cookies.putAll(navegador.cookies);
        navegador.ingresar(Navegador.crear(cuentas, Rol.CONSULTA).correo(), Navegador.CLAVE);
        assertNotEquals(anterior.cookies.get("sesion"), navegador.cookies.get("sesion"));
        assertNotEquals(anterior.cookies.get("XSRF-TOKEN"), navegador.cookies.get("XSRF-TOKEN"));
        assertTrue(anterior.pedir("GET", "/api/v1/sesion").cuerpo().get("usuario").isNull());
    }

    @Test
    @DisplayName("Un ingreso fallido responde lo mismo si el correo no existe, la clave no coincide o la cuenta está desactivada")
    void ingresoFallido() throws Exception {
        Usuario activa = Navegador.crear(cuentas, Rol.CONSULTA);
        Usuario desactivada = Navegador.crear(cuentas, Rol.CONSULTA);
        cuentas.modificar(desactivada.id(), u -> u.conActivo(false), false);
        Navegador navegador = new Navegador(puerto);
        Respuesta esperada = navegador.ingresar(activa.correo(), "otra clave cualquiera");
        assertEquals(401, esperada.estado());
        assertEquals("ingreso-incorrecto", esperada.codigo());
        for (Respuesta r : List.of(navegador.ingresar("nadie@example.com", Navegador.CLAVE),
                navegador.ingresar("no es un correo", Navegador.CLAVE),
                navegador.ingresar(desactivada.correo(), Navegador.CLAVE),
                navegador.pedir("POST", "/api/v1/sesion", Map.of()))) {
            assertEquals(401, r.estado());
            assertEquals(esperada.cuerpo(), r.cuerpo());
        }
        assertFalse(navegador.cookies.containsKey("sesion"));
    }

    @Test
    @DisplayName("Una sesión vencida deja de servir")
    void vencida() throws Exception {
        Usuario usuario = Navegador.crear(cuentas, Rol.ADMINISTRACION);
        Navegador navegador = Navegador.con(puerto, usuario);
        assertEquals(200, navegador.pedir("GET", "/api/v1/usuarios").estado());
        long hace = System.currentTimeMillis() - 7_201_000;
        base.update("update spring_session set last_access_time = ?, expiry_time = ? where principal_name = ?",
                hace, hace + 7_200_000, usuario.id().toString());
        assertEquals("sin-sesion", navegador.pedir("GET", "/api/v1/usuarios").codigo());
    }

    @Test
    @DisplayName("Con la clave temporal solo se puede cambiarla")
    void claveTemporal() throws Exception {
        Cuentas.Resultado nueva = cuentas.crear("temporal@example.com", Rol.ADMINISTRACION, Optional.empty());
        String temporal = nueva.claveTemporal().orElseThrow();
        Navegador navegador = new Navegador(puerto);
        assertTrue(navegador.ingresar("temporal@example.com", temporal).cuerpo().at("/usuario/debeCambiarClave").asBoolean());
        Respuesta r = navegador.pedir("GET", "/api/v1/usuarios");
        assertEquals(403, r.estado());
        assertEquals("clave-temporal", r.codigo());

        assertEquals("clave-actual-incorrecta", cambiar(navegador, "otra", Navegador.CLAVE).codigo());
        assertEquals("dato-invalido", cambiar(navegador, temporal, "corta").codigo());
        assertEquals("dato-invalido", cambiar(navegador, temporal, "ñ".repeat(37)).codigo(), "son 74 bytes");
        assertEquals("dato-invalido", cambiar(navegador, temporal, temporal).codigo());
        assertEquals(403, navegador.pedir("GET", "/api/v1/usuarios").estado(), "sigue siendo la temporal");

        assertFalse(cambiar(navegador, temporal, Navegador.CLAVE).cuerpo().at("/usuario/debeCambiarClave").asBoolean());
        assertEquals(200, navegador.pedir("GET", "/api/v1/usuarios").estado());
        assertEquals(401, new Navegador(puerto).ingresar("temporal@example.com", temporal).estado());
    }

    @Test
    @DisplayName("Cambiar la propia clave cierra las demás sesiones y conserva la actual, con otro identificador")
    void cambiarLaPropia() throws Exception {
        Usuario usuario = Navegador.crear(cuentas, Rol.CONSULTA);
        Navegador esta = Navegador.con(puerto, usuario);
        Navegador otra = Navegador.con(puerto, usuario);
        String antes = esta.cookies.get("sesion");
        assertEquals(200, cambiar(esta, Navegador.CLAVE, "otra clave distinta").estado());
        assertNotEquals(antes, esta.cookies.get("sesion"));
        assertFalse(esta.pedir("GET", "/api/v1/sesion").cuerpo().get("usuario").isNull());
        assertTrue(otra.pedir("GET", "/api/v1/sesion").cuerpo().get("usuario").isNull());
    }

    @Test
    @DisplayName("Consultar el directorio no crea sesiones. Con cuenta, cuenta como uso y la renueva")
    void consultarElDirectorio() throws Exception {
        Usuario usuario = Navegador.crear(cuentas, Rol.CONSULTA);
        Navegador conSesion = Navegador.con(puerto, usuario);
        String ultimo = "select last_access_time from spring_session where principal_name = ?";
        Long antes = base.queryForObject(ultimo, Long.class, usuario.id().toString());
        Integer cuantas = base.queryForObject("select count(*) from spring_session", Integer.class);
        Navegador nadie = new Navegador(puerto);
        for (String ruta : List.of("/api/v1/catalogos", "/api/v1/instituciones", "/api/v1/instituciones/" + Numeros.id("6"))) {
            assertEquals(200, nadie.pedir("GET", ruta).estado());
            assertEquals(200, conSesion.pedir("GET", ruta).estado());
        }
        assertEquals(Map.of(), nadie.cookies, "ni la sesión ni el token");
        assertEquals(cuantas, base.queryForObject("select count(*) from spring_session", Integer.class));
        assertTrue(base.queryForObject(ultimo, Long.class, usuario.id().toString()) > antes);
    }

    @Test
    @DisplayName("Ni las claves ni los correos llegan a los registros")
    @ExtendWith(OutputCaptureExtension.class)
    void sinValoresEnElRegistro(CapturedOutput salida) throws Exception {
        Navegador navegador = Navegador.con(puerto, Navegador.crear(cuentas, Rol.ADMINISTRACION));
        navegador.ingresar("marca-correo@example.com", "marca-clave-equivocada");
        navegador.pedir("POST", "/api/v1/sesion", List.of("marca-clave"));
        navegador = Navegador.con(puerto, Navegador.crear(cuentas, Rol.ADMINISTRACION));
        navegador.pedir("POST", "/api/v1/usuarios", Map.of("correo", "marca-correo@example.com", "rol", "marca-rol"));
        Respuesta creada = navegador.pedir("POST", "/api/v1/usuarios", Map.of("correo", "marca-correo@example.com", "rol", "CONSULTA"));
        assertEquals(201, creada.estado());
        navegador.pedir("POST", "/api/v1/usuarios", Map.of("correo", "marca-correo@example.com", "rol", "CONSULTA"));
        // Un NUL no cabe en un texto de PostgreSQL: la base rechaza el valor.
        assertEquals(401, navegador.ingresar("marca-correo\u0000@example.com", "marca-clave\u0000").estado());
        for (String registro : List.of(salida.getAll(), BaseDePrueba.registros())) {
            assertFalse(registro.contains("marca-"));
            assertFalse(registro.contains(creada.cuerpo().get("claveTemporal").asString()));
        }
    }

    private static Respuesta cambiar(Navegador navegador, String actual, String nueva) throws Exception {
        return navegador.pedir("PUT", "/api/v1/sesion/clave", Map.of("actual", actual, "nueva", nueva));
    }
}
