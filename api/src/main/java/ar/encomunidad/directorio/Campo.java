package ar.encomunidad.directorio;

/** Qué informa un {@link Dato}. */
public enum Campo {
    TELEFONO,
    CORREO,
    INSTAGRAM,
    /** Contacto que combina un área, un interno o varios medios, tal como lo escribió la fuente. */
    CONTACTO,
    HORARIO(true),
    DIRECCION(true),
    /** Antecedente: no contradice a la dirección actual. */
    DIRECCION_ANTERIOR,
    ACLARACION_DE_SEDE,
    FUNCION,
    POBLACION,
    ACTIVIDADES,
    OBSERVACIONES,
    REVISION;

    private final boolean unico;

    Campo() {
        this(false);
    }

    Campo(boolean unico) {
        this.unico = unico;
    }

    /**
     * Si se espera un solo valor por institución. Dos horarios distintos son una diferencia entre fuentes;
     * dos teléfonos, no.
     */
    public boolean esUnico() {
        return unico;
    }
}
