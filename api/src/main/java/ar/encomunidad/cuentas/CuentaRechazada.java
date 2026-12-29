package ar.encomunidad.cuentas;

/** Una regla de las cuentas impide el cambio. No lleva el valor que falló. */
public class CuentaRechazada extends RuntimeException {

    public enum Motivo {
        CORREO_INVALIDO,
        CORREO_REPETIDO,
        CLAVE_INVALIDA,
        CLAVE_REPETIDA,
        CLAVE_ACTUAL_INCORRECTA,
        CUENTA_INEXISTENTE,
        ULTIMA_ADMINISTRACION
    }

    private final Motivo motivo;

    public CuentaRechazada(Motivo motivo) {
        super(motivo.name());
        this.motivo = motivo;
    }

    public Motivo motivo() {
        return motivo;
    }
}
