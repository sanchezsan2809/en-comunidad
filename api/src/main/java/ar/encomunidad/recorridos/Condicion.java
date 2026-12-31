package ar.encomunidad.recorridos;

import ar.encomunidad.directorio.Gestion;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Cuándo corresponde un paso. Un campo vacío admite cualquier caso. */
public record Condicion(Optional<Edad> edad, Optional<Gestion> gestion, Optional<Boolean> conEquipoDeOrientacion) {

    public static final Condicion SIEMPRE = new Condicion(Optional.empty(), Optional.empty(), Optional.empty());

    public Condicion {
        Objects.requireNonNull(edad, "edad");
        Objects.requireNonNull(gestion, "gestion");
        Objects.requireNonNull(conEquipoDeOrientacion, "conEquipoDeOrientacion");
    }

    /** Falso solo si una respuesta lo contradice: ante la duda, el paso se muestra. */
    public boolean admite(Contexto contexto) {
        return compatible(edad, contexto.edad()) && compatible(gestion, contexto.gestion())
                && compatible(conEquipoDeOrientacion, contexto.conEquipoDeOrientacion());
    }

    /** Lo que falta contestar para saber si el paso corresponde. */
    public Set<Pregunta> dependeDe(Contexto contexto) {
        Set<Pregunta> faltan = EnumSet.noneOf(Pregunta.class);
        if (edad.isPresent() && contexto.edad().isEmpty()) {
            faltan.add(Pregunta.EDAD);
        }
        if (gestion.isPresent() && contexto.gestion().isEmpty()) {
            faltan.add(Pregunta.GESTION);
        }
        if (conEquipoDeOrientacion.isPresent() && contexto.conEquipoDeOrientacion().isEmpty()) {
            faltan.add(Pregunta.EQUIPO_DE_ORIENTACION);
        }
        return faltan;
    }

    private static <T> boolean compatible(Optional<T> pedido, Optional<T> respuesta) {
        return pedido.isEmpty() || respuesta.isEmpty() || pedido.equals(respuesta);
    }
}
