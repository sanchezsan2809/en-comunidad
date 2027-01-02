package ar.encomunidad.red;

import java.util.Objects;

/**
 * Lo que una institución cumple en la red, por ejemplo Niñez. No es su tipo: dos del mismo tipo pueden cumplir funciones
 * distintas, y una sola puede cumplir varias.
 *
 * @param codigo         identifica a la función y agrupa a quienes la cumplen
 * @param siempreVisible si forma parte de la red esencial, que se muestra en todas las consultas (RF-07)
 * @param distrital      si se cumple para todo el partido. Es de la función: qué territorio informó cada institución lo
 *                       dice su cobertura
 */
public record Funcion(String codigo, String nombre, boolean siempreVisible, boolean distrital) {

    public Funcion {
        Objects.requireNonNull(codigo, "codigo");
        Objects.requireNonNull(nombre, "nombre");
        if (codigo.isBlank() || nombre.isBlank()) {
            throw new IllegalArgumentException("El código y el nombre de la función no pueden estar en blanco");
        }
    }

    /** Una que no es distrital. Así llegan las del archivo, que no lo informa. */
    public Funcion(String codigo, String nombre, boolean siempreVisible) {
        this(codigo, nombre, siempreVisible, false);
    }
}
