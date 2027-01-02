package ar.encomunidad.directorio;

/**
 * Una institución que cumple una función.
 *
 * @param cobertura por qué figura: la función que cumple y para qué localidades
 */
public record Organismo(Ficha ficha, Cobertura cobertura) {
}
