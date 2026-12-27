package ar.encomunidad.directorio;

import java.util.Objects;
import java.util.Optional;

/**
 * Si un dato sirve hoy (RF-28).
 *
 * @param desde cuándo se confirmó o se descartó. Vacía si no se sabe
 */
public record Vigencia(Estado estado, Optional<Fecha> desde) {

    public enum Estado {
        /** Alguien lo comprobó con la institución. Una revisión de documentos no alcanza. */
        CONFIRMADO,
        POR_CONFIRMAR,
        /** Ya no sirve. Se conserva para que nadie lo vuelva a cargar como nuevo. */
        DESCARTADO
    }

    public Vigencia {
        Objects.requireNonNull(estado, "estado");
        Objects.requireNonNull(desde, "desde");
    }
}
