package ar.encomunidad.red;

import java.util.Objects;

/** Localidad del partido de Pilar. Se compara por el texto exacto: no se normalizan mayúsculas ni tildes. */
public record Localidad(String nombre) {

    public Localidad {
        Objects.requireNonNull(nombre, "nombre");
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre de la localidad no puede estar en blanco");
        }
    }
}
