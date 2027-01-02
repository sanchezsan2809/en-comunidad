package ar.encomunidad.web;

import static java.util.stream.Collectors.toCollection;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.web.Navegador.Respuesta;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** Llama directo a la API, como lo haría alguien que no usa la web (RF-26). */
@PruebaHttp
class PermisosTest {

    /** Quién usa cada ruta. Una ruta nueva hace fallar la prueba hasta que se la agregue acá. */
    private static final Map<String, Quien> RUTAS = Map.ofEntries(
            Map.entry("GET /api/v1/catalogos", Quien.TODOS),
            Map.entry("GET /api/v1/localidades", Quien.TODOS),
            Map.entry("GET /api/v1/red", Quien.TODOS),
            Map.entry("GET /api/v1/relevamiento", Quien.TODOS),
            Map.entry("GET /api/v1/instituciones", Quien.TODOS),
            Map.entry("GET /api/v1/instituciones/{id}", Quien.TODOS),
            Map.entry("GET /api/v1/instituciones/{id}/red", Quien.TODOS),
            Map.entry("GET /api/v1/recorridos/situaciones", Quien.TODOS),
            Map.entry("POST /api/v1/recorridos/consulta", Quien.TODOS),
            Map.entry("GET /api/v1/sesion", Quien.TODOS),
            Map.entry("POST /api/v1/sesion", Quien.TODOS),
            Map.entry("DELETE /api/v1/sesion", Quien.TODOS),
            Map.entry("PUT /api/v1/sesion/clave", Quien.CON_CUENTA),
            Map.entry("POST /api/v1/propuestas", Quien.CON_CUENTA),
            Map.entry("GET /api/v1/propuestas/mias", Quien.CON_CUENTA),
            Map.entry("GET /api/v1/propuestas/{id}", Quien.CON_CUENTA),
            Map.entry("POST /api/v1/propuestas/{id}/respuesta", Quien.CON_CUENTA),
            // Con cuenta se llega. Lo que puede cada una en un acuerdo lo comprueba AcuerdosTest.
            Map.entry("GET /api/v1/instituciones/{id}/acuerdos", Quien.CON_CUENTA),
            Map.entry("POST /api/v1/acuerdos", Quien.CON_CUENTA),
            Map.entry("POST /api/v1/acuerdos/{id}/versiones", Quien.CON_CUENTA),
            Map.entry("POST /api/v1/acuerdos/{id}/versiones/{version}/conformidad", Quien.CON_CUENTA),
            Map.entry("POST /api/v1/acuerdos/{id}/versiones/{version}/rechazo", Quien.CON_CUENTA),
            Map.entry("PUT /api/v1/acuerdos/{id}/partes/{institucion}", Quien.CON_CUENTA),
            Map.entry("POST /api/v1/acuerdos/{id}/baja", Quien.CON_CUENTA),
            Map.entry("POST /api/v1/acuerdos/{id}/borrado", Quien.CON_CUENTA),
            Map.entry("GET /api/v1/acuerdos/{id}/historial", Quien.CON_CUENTA),
            Map.entry("GET /api/v1/propuestas", Quien.REVISION),
            Map.entry("POST /api/v1/propuestas/{id}/aprobacion", Quien.REVISION),
            Map.entry("POST /api/v1/propuestas/{id}/rechazo", Quien.REVISION),
            Map.entry("POST /api/v1/propuestas/{id}/pedido-de-datos", Quien.REVISION),
            Map.entry("GET /api/v1/instituciones/{id}/historial", Quien.REVISION),
            Map.entry("GET /api/v1/recorridos/versiones", Quien.ADMINISTRACION),
            Map.entry("GET /api/v1/recorridos/versiones/{id}", Quien.ADMINISTRACION),
            Map.entry("GET /api/v1/recorridos/versiones/{id}/diferencias", Quien.ADMINISTRACION),
            Map.entry("POST /api/v1/recorridos/versiones", Quien.ADMINISTRACION),
            Map.entry("PUT /api/v1/recorridos/versiones/{id}", Quien.ADMINISTRACION),
            Map.entry("POST /api/v1/recorridos/versiones/{id}/publicacion", Quien.ADMINISTRACION),
            Map.entry("POST /api/v1/recorridos/versiones/{id}/retiro", Quien.ADMINISTRACION),
            Map.entry("GET /api/v1/usuarios", Quien.ADMINISTRACION),
            Map.entry("POST /api/v1/usuarios", Quien.ADMINISTRACION),
            Map.entry("PATCH /api/v1/usuarios/{id}", Quien.ADMINISTRACION));

    private enum Quien { TODOS, CON_CUENTA, REVISION, ADMINISTRACION }

    @LocalServerPort
    private int puerto;

    @Autowired
    private Cuentas cuentas;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping rutas;

    @Test
    @DisplayName("Toda ruta declara quién la usa")
    void todasDeclaradas() {
        TreeSet<String> publicadas = rutas.getHandlerMethods().entrySet().stream()
                .filter(e -> e.getValue().getBeanType().getName().startsWith("ar.encomunidad"))
                .flatMap(e -> e.getKey().getMethodsCondition().getMethods().stream()
                        .flatMap(m -> e.getKey().getPatternValues().stream().map(r -> m + " " + r)))
                .collect(toCollection(TreeSet::new));
        assertEquals(new TreeSet<>(RUTAS.keySet()), publicadas);
    }

    @Test
    @DisplayName("Cada ruta responde según el rol: 401 sin sesión y 403 sin permiso")
    void cadaRutaPorCadaRol() throws Exception {
        List<Executable> casos = new ArrayList<>();
        for (Map.Entry<String, Quien> ruta : RUTAS.entrySet()) {
            for (Optional<Rol> rol : Stream.concat(Stream.of(Optional.<Rol>empty()), Stream.of(Rol.values()).map(Optional::of)).toList()) {
                // Un navegador por caso: la propia ruta puede cerrar la sesión.
                Navegador navegador = rol.isEmpty() ? new Navegador(puerto)
                        : Navegador.con(puerto, Navegador.crear(cuentas, rol.get()));
                String[] partes = ruta.getKey().split(" ");
                Respuesta r = navegador.pedir(partes[0], partes[1].replace("{version}", "1")
                        .replace("{institucion}", Numeros.id("7")).replace("{id}",
                        partes[1].contains("usuarios") ? UUID.randomUUID().toString() : Numeros.id("6")),
                        partes[0].equals("GET") ? null : Map.of());
                String esperado = switch (ruta.getValue()) {
                    case TODOS -> "";
                    case CON_CUENTA -> rol.isPresent() ? "" : "sin-sesion";
                    case REVISION -> rol.map(x -> x == Rol.CONSULTA ? "sin-permiso" : "").orElse("sin-sesion");
                    case ADMINISTRACION -> rol.map(x -> x == Rol.ADMINISTRACION ? "" : "sin-permiso").orElse("sin-sesion");
                };
                String caso = ruta.getKey() + " con " + rol.map(Rol::name).orElse("nadie");
                casos.add(() -> assertEquals(esperado, r.codigo().startsWith("sin-") ? r.codigo() : "", caso));
                casos.add(() -> assertEquals(esperado.equals("sin-sesion"), r.estado() == 401 && !r.codigo().equals("ingreso-incorrecto"), caso));
                casos.add(() -> assertEquals(esperado.equals("sin-permiso"), r.estado() == 403, caso));
            }
        }
        assertEquals(RUTAS.size() * 4 * 3, casos.size());
        assertAll(casos);
    }

    @Test
    @DisplayName("Ni siquiera administración llega a una ruta que no se habilitó")
    void sinHabilitar() throws Exception {
        Navegador administracion = Navegador.con(puerto, Navegador.crear(cuentas, Rol.ADMINISTRACION));
        assertEquals("sin-permiso", administracion.pedir("GET", "/api/v1/nada").codigo());
        assertEquals("sin-permiso", administracion.pedir("POST", "/api/v1/instituciones", Map.of()).codigo());
        assertEquals("sin-permiso", administracion.pedir("GET", "/actuator").codigo());
    }

    @Test
    @DisplayName("Sin el token de CSRF, o con otro, no se puede modificar nada")
    void sinCsrf() throws Exception {
        Navegador administracion = Navegador.con(puerto, Navegador.crear(cuentas, Rol.ADMINISTRACION));
        int antes = cuentas.todas().size();
        Map<String, String> nueva = Map.of("correo", "csrf@example.com", "rol", "CONSULTA");
        for (Optional<String> token : List.of(Optional.<String>empty(), Optional.of("otro"))) {
            Respuesta r = administracion.enviar("POST", "/api/v1/usuarios", nueva, token);
            assertEquals(403, r.estado());
            assertEquals("csrf-invalido", r.codigo());
        }
        assertEquals("csrf-invalido", new Navegador(puerto).enviar("POST", "/api/v1/sesion", Map.of(), Optional.empty()).codigo());
        assertEquals(antes, cuentas.todas().size());
    }
}
