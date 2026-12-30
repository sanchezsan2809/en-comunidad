package ar.encomunidad.directorio;

import java.util.Optional;

/** Lo que una institución tiene una sola vez, a diferencia de sus datos. */
public enum Atributo {
    NOMBRE,
    TIPO,
    LOCALIDAD,
    GESTION;

    /** Vacío si no está informado. */
    public Optional<String> de(Ficha ficha) {
        return switch (this) {
            case NOMBRE -> Optional.of(ficha.institucion().nombre());
            case TIPO -> Optional.of(ficha.institucion().tipo().nombre());
            case LOCALIDAD -> Optional.of(ficha.institucion().localidad().nombre());
            case GESTION -> ficha.gestion().map(Enum::name);
        };
    }
}
