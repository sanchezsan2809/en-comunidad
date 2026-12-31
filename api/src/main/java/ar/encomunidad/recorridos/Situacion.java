package ar.encomunidad.recorridos;

import java.util.Objects;
import java.util.Optional;

/**
 * Lo que puede pasar en una escuela, en general. Nunca un caso.
 *
 * @param aclaracion qué no cubre, si se puede confundir con otra
 */
public record Situacion(String codigo, String nombre, Optional<String> aclaracion) {

    public Situacion {
        Objects.requireNonNull(aclaracion, "aclaracion");
        if (codigo.isBlank() || nombre.isBlank() || aclaracion.filter(String::isBlank).isPresent()) {
            throw new IllegalArgumentException("El código, el nombre y la aclaración no pueden estar en blanco");
        }
    }
}
