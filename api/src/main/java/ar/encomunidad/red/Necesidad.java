package ar.encomunidad.red;

import java.util.Arrays;

/** Necesidad que una institución ayuda a cubrir. Las etiquetas son las del MVP (NEEDS en mvp/app-tools.js). */
public enum Necesidad {
    CONTINUIDAD_EDUCATIVA("Continuidad educativa"),
    ALIMENTACION_Y_APOYO_MATERIAL("Alimentación y apoyo material"),
    SALUD("Salud"),
    PROTECCION_Y_ACCESO_A_DERECHOS("Protección y acceso a derechos"),
    CULTURA_Y_LECTURA("Cultura y lectura"),
    DEPORTE_Y_RECREACION("Deporte y recreación"),
    PARTICIPACION_Y_ACOMPANAMIENTO_COMUNITARIO("Participación y acompañamiento comunitario"),
    RESPUESTA_A_EMERGENCIAS("Respuesta a emergencias");

    private final String etiqueta;

    Necesidad(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    /** @throws IllegalArgumentException si la etiqueta no coincide exactamente con ninguna necesidad */
    public static Necesidad desdeEtiqueta(String etiqueta) {
        return Arrays.stream(values())
                .filter(n -> n.etiqueta.equals(etiqueta))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Necesidad desconocida: \"" + etiqueta + "\""));
    }
}
