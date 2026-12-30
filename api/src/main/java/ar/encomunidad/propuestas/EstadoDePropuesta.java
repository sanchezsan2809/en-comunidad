package ar.encomunidad.propuestas;

public enum EstadoDePropuesta {
    /** Espera que alguien la revise. */
    PENDIENTE,
    /** Quien revisa pidió algo más. Espera a quien la envió. */
    CON_DATOS_PEDIDOS,
    APROBADA,
    RECHAZADA
}
