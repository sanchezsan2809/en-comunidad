package ar.encomunidad.acuerdos;

/** Lo que se quiso hacer con un acuerdo no se puede. El mensaje es para quien lo intentó y nunca cita lo que escribió. */
public class AcuerdoRechazado extends RuntimeException {

    public enum Motivo {
        INVALIDO,
        /** No existe, o quien pregunta no puede saber que existe. */
        INEXISTENTE,
        /** Lo ve, pero no puede hacer eso. */
        SIN_PERMISO,
        /** La versión ya se confirmó, se rechazó o se reemplazó. */
        VERSION_RESUELTA,
        VERSION_VENCIDA,
        /** Hay otra versión esperando conformidad. */
        VERSION_ABIERTA,
        CONFORMIDAD_REPETIDA,
        /** Se dio de baja: ya no cambia. */
        DE_BAJA
    }

    private final Motivo motivo;

    public AcuerdoRechazado(Motivo motivo, String mensaje) {
        super(mensaje);
        this.motivo = motivo;
    }

    static AcuerdoRechazado invalido(String mensaje) {
        return new AcuerdoRechazado(Motivo.INVALIDO, mensaje);
    }

    static AcuerdoRechazado inexistente() {
        return new AcuerdoRechazado(Motivo.INEXISTENTE, "Ese acuerdo no existe.");
    }

    static AcuerdoRechazado sinPermiso(String mensaje) {
        return new AcuerdoRechazado(Motivo.SIN_PERMISO, mensaje);
    }

    public Motivo motivo() {
        return motivo;
    }
}
