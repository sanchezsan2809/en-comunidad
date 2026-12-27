package ar.encomunidad.directorio;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Fecha con la precisión que informó la fuente: un año o un día. «2024» no se completa como 1/1/2024.
 *
 * @param iso {@code AAAA} o {@code AAAA-MM-DD}
 */
public record Fecha(String iso) {

    private static final Pattern ANIO = Pattern.compile("[12]\\d{3}");

    /** @throws IllegalArgumentException si no es un año ni un día que exista */
    public Fecha {
        Objects.requireNonNull(iso, "iso");
        if (!ANIO.matcher(iso).matches() && !esDia(iso)) {
            // Sin el valor: puede ser un dato personal mal ubicado.
            throw new IllegalArgumentException("no es un año ni una fecha AAAA-MM-DD");
        }
    }

    private static boolean esDia(String iso) {
        try {
            LocalDate.parse(iso);
            return true;
        } catch (DateTimeException e) {
            return false;
        }
    }
}
