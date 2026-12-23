package ar.encomunidad.directorio;

import ar.encomunidad.red.Institucion;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Lo que el directorio publica de una institución: la del dominio más los datos que la consulta de red no necesita.
 * No tiene contactos.
 *
 * @param gestion   vacía cuando la fuente no la informa
 * @param precision vacía cuando no se conoce o cuando la sede no tiene punto
 */
public record Ficha(
        Institucion institucion,
        Optional<String> direccion,
        List<String> alias,
        Optional<Gestion> gestion,
        Optional<Precision> precision) {

    public Ficha {
        Objects.requireNonNull(institucion, "institucion");
        Objects.requireNonNull(direccion, "direccion");
        Objects.requireNonNull(gestion, "gestion");
        Objects.requireNonNull(precision, "precision");
        alias = List.copyOf(alias);
        if (precision.isPresent() && institucion.punto().isEmpty()) {
            throw new IllegalArgumentException("Hay precisión pero no hay coordenadas");
        }
    }
}
