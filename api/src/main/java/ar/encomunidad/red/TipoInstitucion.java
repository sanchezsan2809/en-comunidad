package ar.encomunidad.red;

import java.util.Objects;

/** Tipo de institución, por ejemplo Clubes de barrio o Salud. Se compara por el texto exacto: no se normalizan mayúsculas ni tildes. */
public record TipoInstitucion(String nombre) {

    public TipoInstitucion {
        Objects.requireNonNull(nombre, "nombre");
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El tipo de institución no puede estar en blanco");
        }
    }
}
