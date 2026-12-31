package ar.encomunidad.acuerdos;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Una de las dos instituciones del acuerdo.
 *
 * @param contacto vacío solo si se borraron los textos
 */
public record Parte(UUID institucion, Optional<Contacto> contacto) {

    public Parte {
        Objects.requireNonNull(institucion);
        Objects.requireNonNull(contacto);
    }

    public Parte(UUID institucion, Contacto contacto) {
        this(institucion, Optional.of(contacto));
    }
}
