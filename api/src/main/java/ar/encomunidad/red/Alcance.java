package ar.encomunidad.red;

/** Hasta dónde llega una consulta. Cada implementación es una estrategia (patrón Strategy). */
@FunctionalInterface
public interface Alcance {

    boolean incluye(Institucion candidata);
}
