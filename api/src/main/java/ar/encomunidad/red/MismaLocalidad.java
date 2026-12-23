package ar.encomunidad.red;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Toda la localidad. Si se consulta un recursero, suma las sedes externas que ese recursero
 * asigna a la localidad, sin cambiar la localidad real de la sede.
 */
public record MismaLocalidad(Localidad localidad, Optional<String> recursero) implements Alcance {

    public MismaLocalidad {
        Objects.requireNonNull(localidad, "localidad");
        Objects.requireNonNull(recursero, "recursero");
    }

    public MismaLocalidad(Localidad localidad) {
        this(localidad, Optional.empty());
    }

    @Override
    public boolean incluye(Institucion candidata) {
        return candidata.localidad().equals(localidad)
                || recursero.map(r -> candidata.recurseros().getOrDefault(r, Set.of()).contains(localidad))
                        .orElse(false);
    }
}
