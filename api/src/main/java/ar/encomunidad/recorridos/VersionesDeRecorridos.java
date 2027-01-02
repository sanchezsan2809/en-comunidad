package ar.encomunidad.recorridos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Para mantener los recorridos. Consultarlos es otra cosa: ver {@link Recorridos}. */
public interface VersionesDeRecorridos {

    /** Por situación y versión. */
    List<VersionDeRecorrido> todas();

    Optional<VersionDeRecorrido> porId(UUID id);

    /**
     * Todas las versiones de la misma situación, bloqueadas hasta que termine la transacción: los cambios de una situación
     * van de a uno.
     *
     * @return vacía si no existe
     */
    List<VersionDeRecorrido> paraCambiar(UUID id);

    void agregar(VersionDeRecorrido nueva);

    /** El contenido de un borrador y su edición. */
    void guardarBorrador(VersionDeRecorrido version);

    /** El estado y la validación, sin tocar el contenido. */
    void guardarEstado(VersionDeRecorrido version);
}
