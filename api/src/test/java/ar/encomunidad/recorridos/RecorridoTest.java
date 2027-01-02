package ar.encomunidad.recorridos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Gestion;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RecorridoTest {

    private static final Validacion VALIDACION = new Validacion("Coordinación (ficticia)", LocalDate.of(2026, 12, 31));

    @ParameterizedTest(name = "pide {0} {1} {2}, contestan {3} {4} {5}: {6}, falta {7}")
    @CsvSource(nullValues = "-", value = {
            "-, -, -, -, -, -, true, ''",
            "-, -, -, ADULTA, PRIVADA, false, true, ''",
            "MENOR_DE_18, -, -, MENOR_DE_18, -, -, true, ''",
            "MENOR_DE_18, -, -, ADULTA, -, -, false, ''",
            "MENOR_DE_18, -, -, -, -, -, true, EDAD",
            "-, ESTATAL, -, -, ESTATAL, -, true, ''",
            "-, ESTATAL, -, -, COMUNITARIA, -, false, ''",
            "-, ESTATAL, -, -, -, -, true, GESTION",
            "-, -, true, -, -, true, true, ''",
            "-, -, true, -, -, false, false, ''",
            "-, -, false, -, -, false, true, ''",
            "-, -, false, -, -, true, false, ''",
            "-, -, false, -, -, -, true, EQUIPO_DE_ORIENTACION",
            "MENOR_DE_18, ESTATAL, true, -, ESTATAL, -, true, EDAD EQUIPO_DE_ORIENTACION",
            "MENOR_DE_18, ESTATAL, true, -, PRIVADA, -, false, EDAD EQUIPO_DE_ORIENTACION"})
    @DisplayName("Un paso se oculta solo si una respuesta lo contradice. Sin respuesta, dice de qué depende")
    void condiciones(Edad edad, Gestion gestion, Boolean equipo, Edad suEdad, Gestion suGestion, Boolean suEquipo,
            boolean admite, String faltan) {
        Condicion condicion = new Condicion(Optional.ofNullable(edad), Optional.ofNullable(gestion), Optional.ofNullable(equipo));
        Contexto contexto = new Contexto(Optional.ofNullable(suEdad), Optional.ofNullable(suGestion), Optional.ofNullable(suEquipo));
        assertEquals(admite, condicion.admite(contexto));
        assertEquals(faltan, String.join(" ", condicion.dependeDe(contexto).stream().map(Enum::name).toList()));
    }

    @Test
    @DisplayName("Un borrador se publica con quien lo validó, y uno publicado se retira. No hay otros pasos")
    void transiciones() {
        Recorrido borrador = borrador(1, 2);
        Recorrido publicado = borrador.publicar(VALIDACION);
        Recorrido retirado = publicado.retirar();
        assertEquals(EstadoDeRecorrido.PUBLICADO, publicado.estado());
        assertEquals(EstadoDeRecorrido.RETIRADO, retirado.estado());
        assertEquals(Optional.of(VALIDACION), retirado.validacion());
        assertEquals(borrador.pasos(), retirado.pasos());
        assertThrows(IllegalStateException.class, borrador::retirar);
        assertThrows(IllegalStateException.class, () -> publicado.publicar(VALIDACION));
        assertThrows(IllegalStateException.class, () -> retirado.publicar(VALIDACION));
        assertThrows(IllegalStateException.class, retirado::retirar);
    }

    @Test
    @DisplayName("Solo se edita un borrador. Copiar uno publicado da un borrador sin validar, con los mismos pasos")
    void edicion() {
        Recorrido borrador = borrador(1, 2);
        Recorrido editado = borrador.editar(borrador.fuente(), borrador(1).pasos(), List.of());
        assertEquals(1, editado.pasos().size());
        Recorrido publicado = borrador.publicar(VALIDACION);
        assertThrows(IllegalStateException.class, () -> publicado.editar(borrador.fuente(), borrador.pasos(), List.of()));
        assertThrows(IllegalStateException.class,
                () -> publicado.retirar().editar(borrador.fuente(), borrador.pasos(), List.of()));
        Recorrido copia = publicado.copiar(2);
        assertEquals(borrador.copiar(2), copia);
        assertEquals(Optional.empty(), copia.validacion());
        Paso uno = borrador.pasos().getFirst();
        assertThrows(IllegalArgumentException.class, () -> borrador.editar(borrador.fuente(), List.of(uno, new Paso(uno.clave(), 2,
                "Otro", 1, Condicion.SIEMPRE, Optional.empty(), List.of())), List.of()));
    }

    @Test
    @DisplayName("Rechaza uno publicado sin validar, un borrador validado, y pasos desordenados o sin página")
    void invalidos() {
        Recorrido valido = borrador(1);
        for (EstadoDeRecorrido estado : Set.of(EstadoDeRecorrido.PUBLICADO, EstadoDeRecorrido.RETIRADO)) {
            assertThrows(IllegalArgumentException.class, () -> new Recorrido(valido.situacion(), 1, estado, valido.fuente(),
                    Optional.empty(), valido.pasos(), List.of()));
        }
        assertThrows(IllegalArgumentException.class, () -> new Recorrido(valido.situacion(), 1, EstadoDeRecorrido.BORRADOR,
                valido.fuente(), Optional.of(VALIDACION), valido.pasos(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> borrador());
        assertThrows(IllegalArgumentException.class, () -> borrador(1, 3));
        assertThrows(IllegalArgumentException.class, () -> borrador(2, 1));
        assertThrows(IllegalArgumentException.class, () -> new Validacion(" ", LocalDate.EPOCH));
        assertThrows(IllegalArgumentException.class, () -> new Cuidado("Texto", 0));
        assertThrows(IllegalArgumentException.class,
                () -> new Paso(1, "Hacer algo", 0, Condicion.SIEMPRE, Optional.empty(), List.of()));
    }

    private static Recorrido borrador(int... ordenes) {
        return new Recorrido(new Situacion("ficticia", "Situación ficticia", Optional.empty()), 1, EstadoDeRecorrido.BORRADOR,
                new Fuente("Guía ficticia", Optional.empty(), Optional.empty()), Optional.empty(),
                Arrays.stream(ordenes)
                        .mapToObj(o -> new Paso(o, "Paso " + o, 10, Condicion.SIEMPRE, Optional.empty(), List.of())).toList(),
                List.of(new Cuidado("Un cuidado", 11)));
    }
}
