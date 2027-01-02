package ar.encomunidad.recorridos;

import ar.encomunidad.directorio.Organismo;
import ar.encomunidad.red.Funcion;
import java.util.List;
import java.util.Objects;

/**
 * Quién cumple una función para la escuela.
 *
 * @param funcion la que pide el paso. Con {@link Resultado#POR_RESPALDO}, la que cumplen los organismos es otra
 */
public record Resolucion(Resultado resultado, Funcion funcion, List<Organismo> organismos) {

    public enum Resultado {
        /** Atienden la localidad de la escuela. */
        EN_LA_LOCALIDAD,
        /** Cumplen la función, pero no se sabe para qué localidades. Hay que confirmarlo. */
        SIN_TERRITORIO,
        /** Nadie cumple la función para esa localidad. Estos cumplen la que la reemplaza. */
        POR_RESPALDO,
        /** El directorio no tiene a nadie. No quiere decir que no exista. */
        FALTA_CARGAR
    }

    public Resolucion {
        Objects.requireNonNull(funcion, "funcion");
        organismos = List.copyOf(organismos);
        if (organismos.isEmpty() != (resultado == Resultado.FALTA_CARGAR)) {
            throw new IllegalArgumentException("Falta cargar solo si no hay ningún organismo");
        }
    }
}
