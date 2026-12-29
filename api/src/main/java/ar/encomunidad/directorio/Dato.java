package ar.encomunidad.directorio;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un valor informado sobre una institución, con su respaldo.
 *
 * @param id         permite señalarlo aunque otro dato tenga el mismo valor
 * @param fuente     vacía si no se sabe. No se completa con la fuente general de la ficha
 * @param aclaracion lo que la fuente advierte sobre el valor
 */
public record Dato(UUID id, Campo campo, String valor, Optional<Fuente> fuente, Vigencia vigencia,
        Optional<String> aclaracion) {

    public Dato {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campo, "campo");
        Objects.requireNonNull(valor, "valor");
        Objects.requireNonNull(fuente, "fuente");
        Objects.requireNonNull(vigencia, "vigencia");
        Objects.requireNonNull(aclaracion, "aclaracion");
        if (valor.isBlank()) {
            throw new IllegalArgumentException("falta el valor");
        }
    }
}
