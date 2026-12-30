package ar.encomunidad.propuestas;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Dónde se guardan las propuestas. */
public interface Propuestas {

    /** Las que envió esa cuenta, de la más nueva a la más vieja. */
    List<Propuesta> de(UUID autor);

    Optional<Propuesta> porId(UUID id);

    /** @throws PropuestaRechazada si ya hay un aviso abierto de la misma cuenta sobre el mismo dato */
    void agregar(Propuesta propuesta);

    /** @throws PropuestaRechazada si la guardada no es la versión anterior a esta */
    void actualizar(Propuesta propuesta);
}
