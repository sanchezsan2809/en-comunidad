package ar.encomunidad.auditoria;

import java.util.List;
import java.util.UUID;

/** Solo suma, como {@link Historial}. Es otro porque un acuerdo no cambia el directorio ni tiene fuente ni revisión. */
public interface HistorialDeAcuerdos {

    /** Dentro de la transacción que cambia el acuerdo: si falla, tampoco cambia. */
    void registrar(CambioDeAcuerdo cambio);

    /** Del más nuevo al más viejo. */
    List<CambioDeAcuerdo> de(UUID acuerdo);
}
