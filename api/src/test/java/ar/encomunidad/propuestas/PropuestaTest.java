package ar.encomunidad.propuestas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.propuestas.Contenido.Alta;
import ar.encomunidad.propuestas.Contenido.Borrado;
import ar.encomunidad.propuestas.Contenido.CorreccionDeDato;
import ar.encomunidad.propuestas.PropuestaRechazada.Motivo;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.TipoInstitucion;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class PropuestaTest {

    private static final UUID AUTORA = UUID.randomUUID();
    private static final UUID REVISORA = UUID.randomUUID();
    private static final UUID INSTITUCION = UUID.randomUUID();
    private static final Instant AHORA = Instant.parse("2026-12-30T12:00:00Z");
    private static final Fuente FUENTE = new Fuente("Guía ficticia", Optional.empty(), Optional.empty());

    private final Propuesta pendiente = new Propuesta(UUID.randomUUID(), AUTORA, AHORA, EstadoDePropuesta.PENDIENTE, 0,
            Optional.of(INSTITUCION), new CorreccionDeDato(Campo.TELEFONO, "107", Optional.empty()), Optional.empty(),
            Optional.of(FUENTE), Optional.empty(), Optional.empty(), Optional.empty());

    @Test
    @DisplayName("Solo se permiten las transiciones previstas")
    void transiciones() {
        Map<EstadoDePropuesta, Set<EstadoDePropuesta>> permitidas = Map.of(
                EstadoDePropuesta.PENDIENTE,
                Set.of(EstadoDePropuesta.CON_DATOS_PEDIDOS, EstadoDePropuesta.APROBADA, EstadoDePropuesta.RECHAZADA),
                EstadoDePropuesta.CON_DATOS_PEDIDOS, Set.of(EstadoDePropuesta.PENDIENTE, EstadoDePropuesta.RECHAZADA),
                EstadoDePropuesta.APROBADA, Set.of(),
                EstadoDePropuesta.RECHAZADA, Set.of());
        for (EstadoDePropuesta desde : EstadoDePropuesta.values()) {
            for (EstadoDePropuesta hacia : EstadoDePropuesta.values()) {
                assertEquals(permitidas.get(desde).contains(hacia), desde.puedePasarA(hacia), desde + " a " + hacia);
            }
        }
    }

    @Test
    @DisplayName("Lo prohibido se rechaza desde cada estado")
    void prohibidas() {
        Propuesta conPedido = pendiente.pedirDatos("¿En qué página?");
        prohibida(() -> conPedido.aprobar(REVISORA, AHORA));
        prohibida(() -> conPedido.pedirDatos("¿Y la fecha?"));
        for (Propuesta resuelta : List.of(pendiente.aprobar(REVISORA, AHORA),
                pendiente.rechazar(REVISORA, MotivoDeRechazo.YA_FIGURA, AHORA))) {
            prohibida(() -> resuelta.aprobar(REVISORA, AHORA));
            prohibida(() -> resuelta.rechazar(REVISORA, MotivoDeRechazo.YA_FIGURA, AHORA));
            prohibida(() -> resuelta.pedirDatos("¿En qué página?"));
        }
    }

    @Test
    @DisplayName("Al rechazar por datos de una persona no queda ningún texto. Con otro motivo, sí")
    void borrado() {
        Propuesta respondida = pendiente.pedirDatos("¿De quién es?")
                .completar(pendiente.contenido(), FUENTE, Optional.of("De alguien"));
        Propuesta borrada = respondida.rechazar(REVISORA, MotivoDeRechazo.DATOS_DE_UNA_PERSONA, AHORA);
        assertEquals(new Borrado(), borrada.contenido());
        assertEquals(List.of(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()),
                List.of(borrada.fuente(), borrada.pedido(), borrada.respuesta(), borrada.valorVisto()));
        assertEquals(AUTORA, borrada.autor());
        assertEquals(Optional.of(new Propuesta.Resolucion(REVISORA, AHORA, Optional.of(MotivoDeRechazo.DATOS_DE_UNA_PERSONA))),
                borrada.resolucion());
        assertEquals(respondida.contenido(),
                respondida.rechazar(REVISORA, MotivoDeRechazo.NO_CORRESPONDE, AHORA).contenido());
    }

    @Test
    @DisplayName("Un pedido nuevo quita la respuesta al anterior")
    void otroPedido() {
        Propuesta otra = pendiente.pedirDatos("¿En qué página?").completar(pendiente.contenido(), FUENTE, Optional.of("La 3"))
                .pedirDatos("¿De qué año?");
        assertEquals(Optional.empty(), otra.respuesta());
        assertEquals(3, otra.version());
    }

    @Test
    @DisplayName("La propia se aprueba solo con el rol y representando a esa institución. Un alta propia, nunca")
    void propia() {
        assertFalse(pendiente.laPuedeAprobar(cuenta(AUTORA, Rol.REVISION, null)));
        assertFalse(pendiente.laPuedeAprobar(cuenta(AUTORA, Rol.REVISION, UUID.randomUUID())));
        assertTrue(pendiente.laPuedeAprobar(cuenta(AUTORA, Rol.REVISION, INSTITUCION)));
        assertFalse(pendiente.laPuedeAprobar(cuenta(AUTORA, Rol.CONSULTA, INSTITUCION)));
        assertTrue(pendiente.laPuedeAprobar(cuenta(REVISORA, Rol.REVISION, null)));

        Propuesta alta = new Propuesta(UUID.randomUUID(), AUTORA, AHORA, EstadoDePropuesta.PENDIENTE, 0, Optional.empty(),
                new Alta("Nueva (ficticia)", new Localidad("Norte"), new TipoInstitucion("Salud"), Optional.empty(), Map.of(),
                        Optional.empty()),
                Optional.empty(), Optional.of(FUENTE), Optional.empty(), Optional.empty(), Optional.empty());
        assertFalse(alta.laPuedeAprobar(cuenta(AUTORA, Rol.ADMINISTRACION, INSTITUCION)));
        assertTrue(alta.laPuedeAprobar(cuenta(REVISORA, Rol.REVISION, null)));
    }

    private static Usuario cuenta(UUID id, Rol rol, UUID institucion) {
        return new Usuario(id, "prueba@example.com", rol, true, false, Optional.ofNullable(institucion));
    }

    private static void prohibida(Executable paso) {
        assertEquals(Motivo.TRANSICION, assertThrows(PropuestaRechazada.class, paso).motivo());
    }
}
