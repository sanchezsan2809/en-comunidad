package ar.encomunidad.cuentas;

/** Son acumulativos: cada uno puede lo de los anteriores. El orden importa. */
public enum Rol {
    /** Consulta y propone. */
    CONSULTA,
    /** Además, revisa. */
    REVISION,
    /** Además, gestiona las cuentas. */
    ADMINISTRACION;

    public boolean incluye(Rol otro) {
        return compareTo(otro) >= 0;
    }
}
