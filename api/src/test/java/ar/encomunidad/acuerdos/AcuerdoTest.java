package ar.encomunidad.acuerdos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.acuerdos.Acuerdo.Situacion;
import ar.encomunidad.acuerdos.AcuerdoRechazado.Motivo;
import ar.encomunidad.acuerdos.Conformidad.Firma;
import ar.encomunidad.acuerdos.Constancia.Medio;
import ar.encomunidad.acuerdos.VersionAcuerdo.Estado;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AcuerdoTest {

    private static final LocalDate HOY = LocalDate.of(2027, 1, 10);
    private static final UUID ESCUELA = UUID.randomUUID();
    private static final UUID CENTRO = UUID.randomUUID();
    private static final Contacto CONTACTO = new Contacto("Dirección", "0230-400-0000");
    private static final Firma FIRMA = new Firma(UUID.randomUUID(), Instant.parse("2027-01-10T12:00:00Z"));
    private static final Optional<Constancia> CUENTA = Optional.empty();

    @ParameterizedTest(name = "{0} y {1}")
    @CsvSource({"CUENTA, CUENTA", "CUENTA, CONSTANCIA", "CONSTANCIA, CUENTA", "CONSTANCIA, CONSTANCIA"})
    @DisplayName("Vale con la segunda conformidad, se dé como se dé")
    void dosConformidades(String una, String otra) {
        Acuerdo con = nuevo(null).aceptar(1, ESCUELA, forma(una), FIRMA, HOY);
        assertEquals(Estado.PENDIENTE, con.version(1).estado());
        assertEquals(Situacion.EN_CONFIRMACION, con.situacion(HOY));
        con = con.aceptar(1, CENTRO, forma(otra), FIRMA, HOY);
        assertEquals(Estado.VIGENTE, con.version(1).estado());
        assertEquals(una.equals("CUENTA"), con.version(1).conformidadDe(ESCUELA).orElseThrow().porLaInstitucion());
        assertEquals(otra.equals("CUENTA"), con.version(1).conformidadDe(CENTRO).orElseThrow().porLaInstitucion());
    }

    @ParameterizedTest(name = "vence en {0} días: {1}")
    @CsvSource({"0, POR_VENCER", "60, POR_VENCER", "61, VIGENTE", ", VIGENTE"})
    @DisplayName("El último día todavía vale, y se avisa con 60 días")
    void vencimiento(Integer dias, Situacion esperada) {
        Acuerdo vigente = vigente(dias == null ? null : HOY.plusDays(dias));
        assertEquals(esperada, vigente.situacion(HOY));
        if (dias != null) {
            assertEquals(Situacion.VENCIDO, vigente.situacion(HOY.plusDays(dias + 1)));
            assertEquals(Estado.VIGENTE, vigente.version(1).estado(), "vencido no se guarda");
        }
    }

    @Test
    @DisplayName("La vigente no cambia hasta que las dos acepten la nueva, y ahí queda reemplazada")
    void renovar() {
        Acuerdo con = vigente(HOY.plusDays(5)).proponer("Talleres", Optional.of(HOY.plusYears(1)), FIRMA, HOY);
        assertEquals(1, con.vigente().orElseThrow().numero());
        rechaza(Motivo.VERSION_ABIERTA, () -> con.proponer("Otra cosa", Optional.empty(), FIRMA, HOY));
        Acuerdo conUna = con.aceptar(2, CENTRO, CUENTA, FIRMA, HOY);
        assertEquals(1, conUna.vigente().orElseThrow().numero());
        Acuerdo renovado = conUna.aceptar(2, ESCUELA, CUENTA, FIRMA, HOY);
        assertEquals(2, renovado.vigente().orElseThrow().numero());
        assertEquals(Estado.REEMPLAZADA, renovado.version(1).estado());
        assertEquals(Situacion.VIGENTE, renovado.situacion(HOY));
        rechaza(Motivo.INVALIDO, () -> renovado.proponer(" Talleres ", Optional.of(HOY.plusYears(1)), FIRMA, HOY));
    }

    @Test
    @DisplayName("Uno vencido se renueva con otra versión")
    void renovarVencido() {
        LocalDate despues = HOY.plusDays(10);
        Acuerdo renovado = vigente(HOY).proponer("Talleres", Optional.empty(), FIRMA, despues);
        assertEquals(Situacion.VENCIDO, renovado.situacion(despues));
        renovado = renovado.aceptar(2, ESCUELA, CUENTA, FIRMA, despues).aceptar(2, CENTRO, CUENTA, FIRMA, despues);
        assertEquals(Situacion.VIGENTE, renovado.situacion(despues));
    }

    @Test
    @DisplayName("No se acepta una vencida ni una que ya no está pendiente, ni dos veces")
    void noSeAcepta() {
        Acuerdo pendiente = nuevo(HOY).aceptar(1, ESCUELA, CUENTA, FIRMA, HOY);
        rechaza(Motivo.VERSION_VENCIDA, () -> pendiente.aceptar(1, CENTRO, CUENTA, FIRMA, HOY.plusDays(1)));
        rechaza(Motivo.CONFORMIDAD_REPETIDA, () -> pendiente.aceptar(1, ESCUELA, CUENTA, FIRMA, HOY));
        rechaza(Motivo.CONFORMIDAD_REPETIDA, () -> pendiente.aceptar(1, ESCUELA, constancia(), FIRMA, HOY));
        rechaza(Motivo.INEXISTENTE, () -> pendiente.aceptar(9, ESCUELA, CUENTA, FIRMA, HOY));
        Acuerdo rechazado = pendiente.rechazar(1, CUENTA);
        assertEquals(Situacion.RECHAZADO, rechazado.situacion(HOY));
        rechaza(Motivo.VERSION_RESUELTA, () -> rechazado.aceptar(1, CENTRO, CUENTA, FIRMA, HOY));
        rechaza(Motivo.VERSION_RESUELTA, () -> rechazado.rechazar(1, CUENTA));
        rechaza(Motivo.VERSION_RESUELTA, () -> vigente(null).aceptar(1, CENTRO, CUENTA, FIRMA, HOY));
        assertEquals(2, rechazado.proponer("Talleres", Optional.empty(), FIRMA, HOY).pendiente().orElseThrow().numero());
        rechaza(Motivo.INVALIDO, () -> nuevo(HOY.minusDays(1)));
    }

    @Test
    @DisplayName("Una cuenta ratifica la constancia, sin borrarla ni sumar otra conformidad")
    void ratificar() {
        Acuerdo vigente = nuevo(null).aceptar(1, ESCUELA, constancia(), FIRMA, HOY).aceptar(1, CENTRO, constancia(), FIRMA, HOY);
        Acuerdo ratificado = vigente.aceptar(1, CENTRO, CUENTA, FIRMA, HOY);
        Conformidad conformidad = ratificado.version(1).conformidadDe(CENTRO).orElseThrow();
        assertTrue(conformidad.porLaInstitucion());
        assertTrue(ratificado.constancia(conformidad.constancia().orElseThrow()).isPresent());
        assertEquals(2, ratificado.version(1).conformidades().size());
        assertFalse(ratificado.version(1).conformidadDe(ESCUELA).orElseThrow().porLaInstitucion());
        rechaza(Motivo.VERSION_RESUELTA, () -> ratificado.aceptar(1, CENTRO, CUENTA, FIRMA, HOY));
    }

    @Test
    @DisplayName("La baja es final. Los textos se pueden borrar igual, y queda lo demás")
    void baja() {
        Acuerdo deBaja = nuevo(null).aceptar(1, ESCUELA, constancia(), FIRMA, HOY).aceptar(1, CENTRO, CUENTA, FIRMA, HOY)
                .darDeBaja(CUENTA, FIRMA.cuando());
        assertEquals(Situacion.DE_BAJA, deBaja.situacion(HOY));
        rechaza(Motivo.DE_BAJA, () -> deBaja.proponer("Talleres", Optional.empty(), FIRMA, HOY));
        rechaza(Motivo.DE_BAJA, () -> deBaja.cambiarContacto(CENTRO, CONTACTO, CUENTA));
        rechaza(Motivo.DE_BAJA, () -> deBaja.aceptar(1, ESCUELA, CUENTA, FIRMA, HOY));
        rechaza(Motivo.DE_BAJA, () -> deBaja.darDeBaja(CUENTA, FIRMA.cuando()));

        Acuerdo borrado = deBaja.borrarTextos(FIRMA.cuando().plusSeconds(5));
        assertEquals(deBaja.baja(), borrado.baja());
        assertTrue(borrado.partes().stream().allMatch(p -> p.contacto().isEmpty()));
        assertTrue(borrado.version(1).proposito().isEmpty());
        assertTrue(borrado.constancias().stream().allMatch(c -> c.cargo().isEmpty()));
        assertEquals(2, borrado.version(1).conformidades().size());
        assertEquals(Situacion.DE_BAJA, vigente(null).borrarTextos(FIRMA.cuando()).situacion(HOY));
    }

    @Test
    @DisplayName("Son dos instituciones distintas, y no falta ningún dato")
    void invalidos() {
        Parte escuela = new Parte(ESCUELA, CONTACTO);
        rechaza(Motivo.INVALIDO, () -> Acuerdo.nuevo(escuela, escuela, "Talleres", Optional.empty(), FIRMA, HOY));
        rechaza(Motivo.INVALIDO, () -> new Contacto(" ", "0230-400-0000"));
        rechaza(Motivo.INVALIDO, () -> new Contacto("Dirección", null));
        rechaza(Motivo.INVALIDO, () -> Acuerdo.nuevo(escuela, new Parte(CENTRO, CONTACTO), "x".repeat(601), Optional.empty(), FIRMA, HOY));
        rechaza(Motivo.INVALIDO, () -> Constancia.nueva(null, Medio.NOTA, HOY));
        rechaza(Motivo.INVALIDO, () -> Constancia.nueva("Dirección", null, HOY));
        rechaza(Motivo.INVALIDO, () -> Constancia.nueva("Dirección", Medio.NOTA, null));
    }

    private static Acuerdo nuevo(LocalDate vencimiento) {
        return Acuerdo.nuevo(new Parte(ESCUELA, CONTACTO), new Parte(CENTRO, CONTACTO), "Acompañar trayectorias",
                Optional.ofNullable(vencimiento), FIRMA, HOY);
    }

    private static Acuerdo vigente(LocalDate vencimiento) {
        return nuevo(vencimiento).aceptar(1, ESCUELA, CUENTA, FIRMA, HOY).aceptar(1, CENTRO, CUENTA, FIRMA, HOY);
    }

    private static Optional<Constancia> forma(String cual) {
        return cual.equals("CUENTA") ? CUENTA : constancia();
    }

    private static Optional<Constancia> constancia() {
        return Optional.of(Constancia.nueva("Dirección", Medio.NOTA, HOY));
    }

    private static void rechaza(Motivo motivo, Executable paso) {
        assertEquals(motivo, assertThrows(AcuerdoRechazado.class, paso).motivo());
    }
}
