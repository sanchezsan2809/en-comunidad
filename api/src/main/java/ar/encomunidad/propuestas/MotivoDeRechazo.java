package ar.encomunidad.propuestas;

/** Se elige de una lista: un texto libre podría repetir el dato que se quiere borrar. */
public enum MotivoDeRechazo {
    NO_SE_PUDO_COMPROBAR,
    YA_FIGURA,
    NO_CORRESPONDE,
    /** Borra lo propuesto (ADR 14). */
    DATOS_DE_UNA_PERSONA
}
