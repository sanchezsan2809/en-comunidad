package ar.encomunidad.propuestas;

public enum EstadoDePropuesta {
    /** Espera que alguien la revise. */
    PENDIENTE,
    /** Quien revisa pidió algo más. Espera a quien la envió. */
    CON_DATOS_PEDIDOS,
    APROBADA,
    RECHAZADA;

    /** Lo resuelto no se reabre, y para aprobar con datos pedidos hay que esperar la respuesta. */
    public boolean puedePasarA(EstadoDePropuesta otro) {
        return switch (this) {
            case PENDIENTE -> otro != PENDIENTE;
            case CON_DATOS_PEDIDOS -> otro == PENDIENTE || otro == RECHAZADA;
            case APROBADA, RECHAZADA -> false;
        };
    }
}
