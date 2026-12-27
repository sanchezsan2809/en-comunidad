package ar.encomunidad.directorio;

import java.net.URI;
import java.util.Objects;
import java.util.Optional;

/**
 * De dónde sale un dato.
 *
 * @param enlace solo {@code http} o {@code https}, porque la web lo muestra como un enlace
 * @param fecha  cuándo lo informó la fuente. Vacía si no lo dice: no se completa con la fecha de carga
 */
public record Fuente(String nombre, Optional<URI> enlace, Optional<Fecha> fecha) {

    public Fuente {
        Objects.requireNonNull(nombre, "nombre");
        Objects.requireNonNull(enlace, "enlace");
        Objects.requireNonNull(fecha, "fecha");
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("falta el nombre");
        }
        if (enlace.isPresent() && !esWeb(enlace.get())) {
            throw new IllegalArgumentException("el enlace no es http ni https");
        }
    }

    private static boolean esWeb(URI enlace) {
        return enlace.getHost() != null
                && ("http".equalsIgnoreCase(enlace.getScheme()) || "https".equalsIgnoreCase(enlace.getScheme()));
    }
}
