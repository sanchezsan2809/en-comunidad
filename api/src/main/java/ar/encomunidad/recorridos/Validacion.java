package ar.encomunidad.recorridos;

import java.time.LocalDate;
import java.util.Objects;

/** @param cargo de quien lo validó. Nunca su nombre */
public record Validacion(String cargo, LocalDate fecha) {

    public Validacion {
        Objects.requireNonNull(fecha, "fecha");
        if (cargo.isBlank()) {
            throw new IllegalArgumentException("Falta el cargo de quien lo validó");
        }
    }
}
