package ar.encomunidad.directorio;

import ar.encomunidad.red.Coordenada;
import ar.encomunidad.red.Localidad;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Lugar donde se atiende. Puede alojar a varias instituciones.
 *
 * @param punto     vacío cuando no tiene coordenadas confirmadas
 * @param precision vacía cuando no se conoce o cuando no hay punto
 */
public record Sede(UUID id, Localidad localidad, Optional<String> direccion, Optional<Coordenada> punto,
        Optional<Precision> precision) {

    public Sede {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(localidad, "localidad");
        Objects.requireNonNull(direccion, "direccion");
        Objects.requireNonNull(punto, "punto");
        Objects.requireNonNull(precision, "precision");
        if (precision.isPresent() && punto.isEmpty()) {
            throw new IllegalArgumentException("Hay precisión pero no hay coordenadas");
        }
    }
}
