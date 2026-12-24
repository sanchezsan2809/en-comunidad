package ar.encomunidad.directorio;

import ar.encomunidad.red.Coordenada;
import java.util.List;

/**
 * Contorno orientativo de una localidad: uno o más polígonos. En cada polígono, el primer anillo es el borde
 * y los demás son huecos. Solo sirve para dibujar: la localidad de una institución es la informada.
 */
public record Perimetro(List<List<List<Coordenada>>> poligonos) {

    private static final int PUNTOS_MINIMOS = 4;

    public Perimetro {
        poligonos = poligonos.stream().map(anillos -> anillos.stream().map(List::copyOf).toList()).toList();
        if (poligonos.isEmpty() || poligonos.stream().anyMatch(List::isEmpty)) {
            throw new IllegalArgumentException("la geometría está vacía");
        }
        for (List<Coordenada> anillo : poligonos.stream().flatMap(List::stream).toList()) {
            if (anillo.size() < PUNTOS_MINIMOS) {
                throw new IllegalArgumentException("un anillo tiene menos de " + PUNTOS_MINIMOS + " puntos");
            }
            if (!anillo.getFirst().equals(anillo.getLast())) {
                throw new IllegalArgumentException("un anillo no está cerrado: el primer punto y el último difieren");
            }
        }
    }
}
