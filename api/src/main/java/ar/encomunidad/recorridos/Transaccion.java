package ar.encomunidad.recorridos;

import java.util.function.Supplier;

/** Hace todo o nada, sin que el dominio conozca a Spring. */
@FunctionalInterface
public interface Transaccion {

    <T> T ejecutar(Supplier<T> pasos);
}
