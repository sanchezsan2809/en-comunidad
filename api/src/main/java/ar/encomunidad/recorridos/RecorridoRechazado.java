package ar.encomunidad.recorridos;

/** Lo que se quiso hacer con un recorrido no se puede. El mensaje es para quien lo intentó y nunca cita lo que escribió. */
public class RecorridoRechazado extends RuntimeException {

    public enum Motivo {
        INVALIDO,
        INEXISTENTE,
        /** Otra persona guardó el borrador después de que se lo abrió. */
        EDICION_VENCIDA,
        /** La versión publicada no es la que se vio al decidir. */
        PUBLICACION_VENCIDA,
        NO_ES_BORRADOR,
        NO_ESTA_PUBLICADO,
        /** Ya se publicó una versión más nueva. */
        BORRADOR_ANTERIOR
    }

    private final Motivo motivo;

    RecorridoRechazado(Motivo motivo, String mensaje) {
        super(mensaje);
        this.motivo = motivo;
    }

    static RecorridoRechazado invalido(String mensaje) {
        return new RecorridoRechazado(Motivo.INVALIDO, mensaje);
    }

    static RecorridoRechazado inexistente() {
        return new RecorridoRechazado(Motivo.INEXISTENTE, "Esa versión no existe.");
    }

    public Motivo motivo() {
        return motivo;
    }
}
