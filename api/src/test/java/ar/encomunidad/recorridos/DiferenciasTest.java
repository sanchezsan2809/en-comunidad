package ar.encomunidad.recorridos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ar.encomunidad.directorio.Fuente;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DiferenciasTest {

    private static final Fuente GUIA = new Fuente("Guía ficticia", Optional.empty(), Optional.empty());

    /** Cada letra es un paso. En mayúscula, dice otra cosa. */
    @ParameterizedTest(name = "de {0} a {1}: {2}")
    @CsvSource(nullValues = "-", value = {
            "abcd, abcd, -",
            "abcd, xabcd, x NUEVO",
            "abcd, abd, c QUITADO",
            "abcd, aBcd, b CAMBIADO",
            // Entre dos vecinos que se cruzan, alcanza con contar uno.
            "abcd, bacd, a MOVIDO",
            "abcd, dabc, d MOVIDO",
            "abcd, bcda, a MOVIDO",
            "abcd, Dabc, d CAMBIADO MOVIDO",
            "abcd, xbad, x NUEVO|a MOVIDO|c QUITADO",
            "ab, xy, x NUEVO|y NUEVO|a QUITADO|b QUITADO"})
    @DisplayName("Un paso nuevo o quitado no cuenta a los demás como movidos, aunque cambie su número")
    void pasos(String antes, String despues, String esperado) {
        Diferencias d = Diferencias.entre(recorrido(antes, GUIA, List.of()), recorrido(despues, GUIA, List.of()));
        assertEquals(esperado == null ? "" : esperado, String.join("|", d.pasos().stream().map(p -> letra(p) + " "
                + String.join(" ", p.que().stream().map(Enum::name).toList())).toList()));
        assertEquals(Optional.empty(), d.fuente());
    }

    @Test
    @DisplayName("También compara la fuente y los cuidados, y solo versiones de la misma situación")
    void loDemas() {
        Cuidado igual = new Cuidado("Igual", 1);
        Cuidado otraPagina = new Cuidado("Corregido", 3);
        Recorrido antes = recorrido("a", GUIA, List.of(new Cuidado("Corregido", 2), igual));
        Recorrido despues = recorrido("a", new Fuente("Guía nueva", Optional.empty(), Optional.empty()), List.of(igual, otraPagina));
        Diferencias d = Diferencias.entre(antes, despues);
        assertEquals("Guía nueva", d.fuente().orElseThrow().despues().nombre());
        assertEquals(List.of(otraPagina), d.cuidadosNuevos());
        assertEquals(List.of(new Cuidado("Corregido", 2)), d.cuidadosQuitados());

        Recorrido ajeno = new Recorrido(new Situacion("otra", "Otra", Optional.empty()), 1, EstadoDeRecorrido.BORRADOR, GUIA,
                Optional.empty(), antes.pasos(), List.of());
        assertEquals(RecorridoRechazado.Motivo.INVALIDO,
                assertThrows(RecorridoRechazado.class, () -> Diferencias.entre(antes, ajeno)).motivo());
    }

    private static String letra(Diferencias.DePaso p) {
        return p.antes().or(p::despues).orElseThrow().accion().toLowerCase();
    }

    private static Recorrido recorrido(String letras, Fuente fuente, List<Cuidado> cuidados) {
        List<Paso> pasos = new ArrayList<>();
        Stream.of(letras.split("")).forEach(l -> pasos.add(new Paso(UUID.nameUUIDFromBytes(l.toLowerCase().getBytes()),
                pasos.size() + 1, l, 1, Condicion.SIEMPRE, Optional.empty(), List.of())));
        return new Recorrido(new Situacion("ficticia", "Ficticia", Optional.empty()), 1, EstadoDeRecorrido.BORRADOR, fuente,
                Optional.empty(), pasos, cuidados);
    }
}
