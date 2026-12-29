package ar.encomunidad.red;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TiposDeDominioTest {

    /** Copia literal de NEEDS en mvp/app-tools.js, en el mismo orden. */
    private static final List<String> ETIQUETAS_DEL_MVP = List.of(
            "Continuidad educativa",
            "Alimentación y apoyo material",
            "Salud",
            "Protección y acceso a derechos",
            "Cultura y lectura",
            "Deporte y recreación",
            "Participación y acompañamiento comunitario",
            "Respuesta a emergencias");

    @Test
    @DisplayName("Las ocho necesidades tienen las etiquetas del MVP y se recuperan desde ellas")
    void ochoEtiquetasValidas() {
        assertEquals(ETIQUETAS_DEL_MVP, Arrays.stream(Necesidad.values()).map(Necesidad::etiqueta).toList());
        for (Necesidad n : Necesidad.values()) {
            assertEquals(n, Necesidad.desdeEtiqueta(n.etiqueta()));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"Vivienda", "salud", "Salud ", "Alimentacion y apoyo material", ""})
    @DisplayName("Una etiqueta de necesidad desconocida se rechaza, sin normalizar el texto")
    void etiquetaDesconocida(String etiqueta) {
        assertThrows(IllegalArgumentException.class, () -> Necesidad.desdeEtiqueta(etiqueta));
    }

    @Test
    @DisplayName("Una etiqueta de necesidad nula se rechaza")
    void etiquetaNula() {
        assertThrows(IllegalArgumentException.class, () -> Necesidad.desdeEtiqueta(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t", " \n "})
    @DisplayName("Funcion, Localidad y TipoInstitucion rechazan texto en blanco")
    void textoEnBlanco(String texto) {
        assertThrows(IllegalArgumentException.class, () -> new Funcion(texto, "Niñez", true));
        assertThrows(IllegalArgumentException.class, () -> new Funcion("ninez", texto, true));
        assertThrows(IllegalArgumentException.class, () -> new Localidad(texto));
        assertThrows(IllegalArgumentException.class, () -> new TipoInstitucion(texto));
    }

    @Test
    @DisplayName("Funcion, Localidad y TipoInstitucion rechazan null")
    void textoNulo() {
        assertThrows(NullPointerException.class, () -> new Funcion(null, "Niñez", true));
        assertThrows(NullPointerException.class, () -> new Funcion("ninez", null, true));
        assertThrows(NullPointerException.class, () -> new Localidad(null));
        assertThrows(NullPointerException.class, () -> new TipoInstitucion(null));
    }

    @Test
    @DisplayName("Los value objects comparan el texto exacto: no normalizan mayúsculas ni tildes")
    void sinNormalizar() {
        List<Function<String, Object>> tipos = List.of(Localidad::new, TipoInstitucion::new);
        for (Function<String, Object> crear : tipos) {
            assertEquals(crear.apply("Del Viso"), crear.apply("Del Viso"));
            assertNotEquals(crear.apply("Del Viso"), crear.apply("del viso"));
            assertNotEquals(crear.apply("Niñez"), crear.apply("Ninez"));
        }
    }
}
