package ar.encomunidad.recorridos;

import java.util.Objects;
import java.util.UUID;

/**
 * Un recorrido como se lo mantiene, con lo que no le importa a quien lo consulta.
 *
 * @param id      se usa en las direcciones, en lugar de la situación
 * @param edicion aumenta cada vez que se guarda el borrador: dos personas no se pisan
 */
public record VersionDeRecorrido(UUID id, int edicion, Recorrido recorrido) {

    public VersionDeRecorrido {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(recorrido, "recorrido");
        if (edicion < 1) {
            throw new IllegalArgumentException("La edición empieza en 1");
        }
    }

    VersionDeRecorrido con(Recorrido otro) {
        return new VersionDeRecorrido(id, edicion, otro);
    }
}
