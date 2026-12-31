package ar.encomunidad.acuerdos;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * La aceptación de una versión por una de las partes. Hay una sola por institución y versión.
 *
 * @param constancia   vacía si la dio una cuenta que representa a la institución
 * @param registrada   cuándo y con qué cuenta quedó registrada
 * @param ratificacion si se dio por constancia y después la confirmó una cuenta de la institución. La constancia queda
 */
public record Conformidad(UUID institucion, Optional<UUID> constancia, Firma registrada, Optional<Firma> ratificacion) {

    public record Firma(UUID usuario, Instant cuando) {

        public Firma {
            Objects.requireNonNull(usuario);
            Objects.requireNonNull(cuando);
        }
    }

    public Conformidad {
        Objects.requireNonNull(institucion);
        Objects.requireNonNull(registrada);
        if (constancia.isEmpty() && ratificacion.isPresent()) {
            throw new IllegalArgumentException("solo se ratifica una constancia");
        }
    }

    /** Si la confirmó la propia institución, y no solo una constancia. */
    public boolean porLaInstitucion() {
        return constancia.isEmpty() || ratificacion.isPresent();
    }

    Conformidad ratificar(Firma firma) {
        return new Conformidad(institucion, constancia, registrada, Optional.of(firma));
    }
}
