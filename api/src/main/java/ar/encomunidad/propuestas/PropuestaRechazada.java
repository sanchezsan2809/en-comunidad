package ar.encomunidad.propuestas;

/** Una propuesta no se puede enviar o completar. El mensaje es para quien la escribe y nunca cita lo que escribió. */
public class PropuestaRechazada extends RuntimeException {

    public enum Motivo {
        INVALIDA,
        INEXISTENTE,
        /** No tiene datos pedidos: no hay nada que responder. */
        SIN_PEDIDO,
        /** Cambió mientras se la modificaba. */
        MODIFICADA,
        /** El dato que señala ya no está vigente. */
        DATO_MODIFICADO,
        AVISO_REPETIDO,
        /** El estado en que está no permite ese paso. */
        TRANSICION,
        /** La envió quien la quiere aprobar. */
        PROPIA
    }

    private final Motivo motivo;

    public PropuestaRechazada(Motivo motivo, String mensaje) {
        super(mensaje);
        this.motivo = motivo;
    }

    static PropuestaRechazada invalida(String mensaje) {
        return new PropuestaRechazada(Motivo.INVALIDA, mensaje);
    }

    public Motivo motivo() {
        return motivo;
    }
}
