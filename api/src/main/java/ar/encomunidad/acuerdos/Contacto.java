package ar.encomunidad.acuerdos;

/** Con quién hablar en una de las partes: un cargo y una vía de la institución, nunca una persona. */
public record Contacto(String cargo, String via) {

    public Contacto {
        cargo = Texto.limpiar("el cargo", cargo, Texto.CORTO);
        via = Texto.limpiar("la vía de contacto", via, Texto.CORTO);
    }
}
