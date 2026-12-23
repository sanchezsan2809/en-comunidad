package ar.encomunidad.directorio;

import java.util.Objects;
import java.util.OptionalInt;

/**
 * Guía de recursos que agrupa instituciones.
 *
 * @param clave identificador que usan las instituciones para referirse a él
 * @param anio  vacío cuando la guía no informa su fecha
 */
public record Recursero(String clave, String nombre, OptionalInt anio) {

    public Recursero {
        Objects.requireNonNull(clave, "clave");
        Objects.requireNonNull(nombre, "nombre");
        Objects.requireNonNull(anio, "anio");
    }
}
