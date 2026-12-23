package ar.encomunidad.web;

import java.text.Collator;
import java.util.Comparator;
import java.util.Locale;
import java.util.function.Function;

/** Orden alfabético del español, el mismo que usa la consulta de red. */
final class OrdenAlfabetico {

    private OrdenAlfabetico() {
    }

    static <T> Comparator<T> por(Function<T, String> texto) {
        return Comparator.comparing(texto, Collator.getInstance(Locale.of("es", "AR")));
    }
}
