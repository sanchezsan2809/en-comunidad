package ar.encomunidad.auditoria;

import java.util.List;
import java.util.UUID;

/** Solo suma, como {@link Historial}. */
public interface HistorialDeRecorridos {

    /** Dentro de la transacción que cambia el recorrido: si falla, tampoco cambia. */
    void registrar(CambioDeRecorrido cambio);

    /** Del más nuevo al más viejo. Vacío si la versión vino con la aplicación y nadie la tocó. */
    List<CambioDeRecorrido> de(UUID recorrido);
}
