package ar.encomunidad.directorio;

import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Localidad;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Qué función se cumple en una atención y para qué localidades.
 *
 * @param localidades vacías si el territorio no está informado. No significa «todo Pilar»
 * @param fuente      vacía si no se sabe de dónde sale
 */
public record Cobertura(UUID id, Atencion atencion, Funcion funcion, Set<Localidad> localidades,
        Optional<Fuente> fuente, Vigencia vigencia) {

    public Cobertura {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(atencion, "atencion");
        Objects.requireNonNull(funcion, "funcion");
        Objects.requireNonNull(fuente, "fuente");
        Objects.requireNonNull(vigencia, "vigencia");
        localidades = Set.copyOf(localidades);
    }

    /** Distingue «no atiende esa localidad» de «no se sabe qué localidades atiende». */
    public boolean territorioInformado() {
        return !localidades.isEmpty();
    }

    /** Falso también si el territorio no está informado. */
    public boolean atiende(Localidad localidad) {
        return localidades.contains(localidad);
    }

    public boolean estaVigente() {
        return vigencia.estado() != Vigencia.Estado.DESCARTADO;
    }
}
