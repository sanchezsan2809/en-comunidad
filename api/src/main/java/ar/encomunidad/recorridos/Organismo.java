package ar.encomunidad.recorridos;

import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Ficha;

/** @param cobertura por qué figura: la función que cumple y para qué localidades */
public record Organismo(Ficha ficha, Cobertura cobertura) {
}
