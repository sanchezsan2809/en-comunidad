package ar.encomunidad.propuestas;

import java.util.function.Supplier;

/** Hace todo o nada. Está acá para que se vea qué tiene que pasar junto, sin que el dominio conozca a Spring. */
@FunctionalInterface
public interface Transaccion {

    <T> T ejecutar(Supplier<T> pasos);
}
