package ar.encomunidad.auditoria;

import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Vigencia;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un cambio publicado en el directorio (RF-25). No se edita ni se borra.
 *
 * @param que           {@link #ALTA}, {@link #COBERTURA}, un campo de la ficha o un atributo
 * @param valorAnterior vacío si no había
 * @param valorNuevo    vacío si solo se descartó un dato o una función
 * @param rolDelRevisor el que tenía al aprobar
 */
public record Cambio(UUID id, UUID institucion, UUID propuesta, String que, Optional<String> valorAnterior,
        Optional<String> valorNuevo, Vigencia.Estado vigencia, Fuente fuente, UUID autor, UUID revisor, Rol rolDelRevisor,
        Instant fecha) {

    public static final String ALTA = "ALTA";
    /** No se llama «FUNCION»: ese es el campo con el texto que la describe. */
    public static final String COBERTURA = "COBERTURA";

    public Cambio {
        Objects.requireNonNull(id);
        Objects.requireNonNull(institucion);
        Objects.requireNonNull(propuesta);
        Objects.requireNonNull(que);
        Objects.requireNonNull(vigencia);
        Objects.requireNonNull(fuente);
        Objects.requireNonNull(autor);
        Objects.requireNonNull(revisor);
        Objects.requireNonNull(rolDelRevisor);
        Objects.requireNonNull(fecha);
        if (valorAnterior.isEmpty() && valorNuevo.isEmpty()) {
            throw new IllegalArgumentException("no cambió nada");
        }
    }
}
