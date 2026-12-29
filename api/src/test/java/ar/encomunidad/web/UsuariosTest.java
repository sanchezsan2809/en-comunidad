package ar.encomunidad.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.web.Navegador.Respuesta;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

@PruebaHttp
class UsuariosTest {

    @LocalServerPort
    private int puerto;

    @Autowired
    private Cuentas cuentas;

    private Navegador administracion;

    @BeforeEach
    void ingresar() throws Exception {
        administracion = Navegador.con(puerto, Navegador.crear(cuentas, Rol.ADMINISTRACION));
    }

    @Test
    @DisplayName("Una cuenta nueva recibe una clave temporal que no se vuelve a mostrar")
    void crear() throws Exception {
        Respuesta r = administracion.pedir("POST", "/api/v1/usuarios",
                Map.of("correo", " Nueva@Example.com ", "rol", "CONSULTA", "institucion", Numeros.id("7")));
        assertEquals(201, r.estado());
        assertEquals("nueva@example.com", r.cuerpo().at("/usuario/correo").asString());
        assertTrue(r.cuerpo().at("/usuario/institucion/nombre").asString().contains("El Trébol"));
        String clave = r.cuerpo().get("claveTemporal").asString();
        assertTrue(clave.matches("([2-9a-hjkmnp-z]{4}-){3}[2-9a-hjkmnp-z]{4}"));
        assertEquals(200, new Navegador(puerto).ingresar("nueva@example.com", clave).estado());

        Respuesta listado = administracion.pedir("GET", "/api/v1/usuarios");
        assertTrue(listado.cuerpo().toString().contains("nueva@example.com"));
        assertFalse(listado.cuerpo().toString().contains(clave));
        assertFalse(listado.cuerpo().toString().contains("bcrypt"));

        assertEquals("correo-repetido", administracion.pedir("POST", "/api/v1/usuarios",
                Map.of("correo", "NUEVA@example.com", "rol", "REVISION")).codigo());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ana", "ana@", "@example.com", "ana@example", "ana@@example.com", "a na@example.com",
            "ana@example..com", "áná@example.com"})
    @DisplayName("Un correo mal escrito se rechaza")
    void correoInvalido(String correo) throws Exception {
        assertEquals("dato-invalido",
                administracion.pedir("POST", "/api/v1/usuarios", Map.of("correo", correo, "rol", "CONSULTA")).codigo());
    }

    @Test
    @DisplayName("Sin rol, con un rol inventado o con una institución que no existe, no se crea")
    void datosInvalidos() throws Exception {
        assertEquals("dato-invalido", administracion.pedir("POST", "/api/v1/usuarios", Map.of("correo", "x@example.com")).codigo());
        assertEquals("pedido-invalido",
                administracion.pedir("POST", "/api/v1/usuarios", Map.of("correo", "x@example.com", "rol", "DIOS")).codigo());
        assertEquals("dato-invalido", administracion.pedir("POST", "/api/v1/usuarios",
                Map.of("correo", "x@example.com", "rol", "CONSULTA", "institucion", UUID.randomUUID().toString())).codigo());
        assertEquals("cuenta-inexistente", modificar(UUID.randomUUID(), Map.of("activo", false)).codigo());
        assertEquals("pedido-invalido", administracion.pedir("PATCH", "/api/v1/usuarios/7", Map.of()).codigo());
    }

    @Test
    @DisplayName("Desactivar, cambiar el rol o generar otra clave cierra las sesiones de esa cuenta en el momento")
    void cierraSesiones() throws Exception {
        for (Map<String, Object> cambio : java.util.List.<Map<String, Object>>of(
                Map.of("activo", false), Map.of("rol", "REVISION"), Map.of("generarClave", true))) {
            Usuario usuario = Navegador.crear(cuentas, Rol.CONSULTA);
            Navegador suyo = Navegador.con(puerto, usuario);
            assertEquals("sin-permiso", suyo.pedir("GET", "/api/v1/usuarios").codigo());
            Respuesta r = modificar(usuario.id(), cambio);
            assertEquals(200, r.estado());
            assertEquals(cambio.containsKey("generarClave"), !r.cuerpo().get("claveTemporal").isNull());
            assertEquals("sin-sesion", suyo.pedir("GET", "/api/v1/usuarios").codigo(), cambio.toString());
        }
    }

    @Test
    @DisplayName("Se cambia solo lo que se manda. La institución se quita con null, y no cierra la sesión")
    void soloLoQueSeManda() throws Exception {
        Usuario usuario = Navegador.crear(cuentas, Rol.REVISION);
        Navegador suyo = Navegador.con(puerto, usuario);
        modificar(usuario.id(), Map.of("institucion", Numeros.id("6")));
        Respuesta igual = modificar(usuario.id(), Map.of("rol", "REVISION", "activo", true));
        assertEquals(Numeros.id("6"), igual.cuerpo().at("/usuario/institucion/id").asString());
        assertEquals(igual.cuerpo().get("usuario"), suyo.pedir("GET", "/api/v1/sesion").cuerpo().get("usuario"));
        Respuesta sin = modificar(usuario.id(), Collections.singletonMap("institucion", null));
        assertTrue(sin.cuerpo().at("/usuario/institucion").isNull());
        assertEquals("REVISION", sin.cuerpo().at("/usuario/rol").asString());
        assertTrue(sin.cuerpo().at("/usuario/activo").asBoolean());
    }

    @Test
    @DisplayName("Generar otra clave deja la anterior sin efecto")
    void otraClave() throws Exception {
        Usuario usuario = Navegador.crear(cuentas, Rol.CONSULTA);
        String clave = modificar(usuario.id(), Map.of("generarClave", true)).cuerpo().get("claveTemporal").asString();
        assertNotEquals(Navegador.CLAVE, clave);
        assertEquals(401, new Navegador(puerto).ingresar(usuario.correo(), Navegador.CLAVE).estado());
        assertTrue(new Navegador(puerto).ingresar(usuario.correo(), clave).cuerpo().at("/usuario/debeCambiarClave").asBoolean());
    }

    private Respuesta modificar(UUID id, Map<String, ?> cambio) throws Exception {
        return administracion.pedir("PATCH", "/api/v1/usuarios/" + id, cambio);
    }
}
