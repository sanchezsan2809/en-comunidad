package ar.encomunidad.red;

import java.util.OptionalDouble;

/** Institución encontrada y su distancia al punto de partida, cuando se puede calcular. */
public record Efector(Institucion institucion, OptionalDouble distanciaKm) {
}
