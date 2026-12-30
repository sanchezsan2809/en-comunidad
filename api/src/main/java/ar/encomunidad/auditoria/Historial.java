package ar.encomunidad.auditoria;

import java.util.List;
import java.util.UUID;

/** Solo suma: no hay forma de editar ni borrar un cambio. */
public interface Historial {

    /** Dentro de la transacción que publica: si falla, tampoco se publica. */
    void registrar(Cambio cambio);

    /** Del más nuevo al más viejo. */
    List<Cambio> de(UUID institucion);
}
