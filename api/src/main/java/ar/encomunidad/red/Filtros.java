package ar.encomunidad.red;

import java.util.function.Predicate;

/**
 * Condiciones combinables con {@code and}, {@code or} y {@code negate}.
 * Es el patrón Specification apoyado en {@link Predicate}.
 */
public final class Filtros {

    private Filtros() {
    }

    public static Predicate<Institucion> ninguno() {
        return i -> true;
    }

    public static Predicate<Institucion> porTipo(TipoInstitucion tipo) {
        return i -> i.tipo().equals(tipo);
    }

    public static Predicate<Institucion> porNecesidad(Necesidad necesidad) {
        return i -> i.necesidades().contains(necesidad);
    }

    public static Predicate<Institucion> porRecursero(String recursero) {
        return i -> i.recurseros().containsKey(recursero);
    }

    public static Predicate<Institucion> conPunto() {
        return i -> i.punto().isPresent();
    }
}
