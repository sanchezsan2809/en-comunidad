package ar.encomunidad.directorio;

import java.util.Objects;
import java.util.UUID;

/**
 * Una institución que atiende en una sede.
 *
 * @param principal si es la que ubica a la institución en la consulta de red. Hay una sola por institución
 */
public record Atencion(UUID id, Sede sede, boolean principal) {

    public Atencion {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(sede, "sede");
    }
}
