package ar.encomunidad.directorio;

import java.util.Objects;
import java.util.Optional;

/**
 * Un valor informado sobre una institución, con su respaldo. Es un value object: mientras el directorio sea un archivo
 * no tiene identidad ni historial.
 *
 * @param fuente     vacía si no se sabe. No se completa con la fuente general de la ficha
 * @param aclaracion lo que la fuente advierte sobre el valor
 */
public record Dato(Campo campo, String valor, Optional<Fuente> fuente, Vigencia vigencia, Optional<String> aclaracion) {

    public Dato {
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
