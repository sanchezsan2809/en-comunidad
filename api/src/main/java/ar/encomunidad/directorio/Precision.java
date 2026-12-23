package ar.encomunidad.directorio;

/** De dónde sale el punto de una sede y, por lo tanto, cuánto se puede confiar en él. */
public enum Precision {
    /** Lo informó el municipio. */
    MUNICIPAL,
    /** Está publicado en la fuente de la institución. */
    FUENTE,
    /** Es una referencia cercana: las distancias que lo usan son aproximadas. */
    REFERENCIA
}
