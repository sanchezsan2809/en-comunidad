package ar.encomunidad.red;

import java.util.Objects;

/** Servicio de la red esencial, por ejemplo Niñez. Agrupa las sedes que lo prestan. Se compara por el texto exacto: no se normalizan mayúsculas ni tildes. */
public record ServicioEsencial(String nombre) {

    public ServicioEsencial {
        Objects.requireNonNull(nombre, "nombre");
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre del servicio esencial no puede estar en blanco");
        }
    }
}
