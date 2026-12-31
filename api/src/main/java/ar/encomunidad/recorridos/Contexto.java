package ar.encomunidad.recorridos;

import ar.encomunidad.directorio.Gestion;
import java.util.Objects;
import java.util.Optional;

/** Lo que contestó quien consulta. Vacío es «no lo sé». No se guarda (ADR 12). */
public record Contexto(Optional<Edad> edad, Optional<Gestion> gestion, Optional<Boolean> conEquipoDeOrientacion) {

    public static final Contexto SIN_RESPUESTAS = new Contexto(Optional.empty(), Optional.empty(), Optional.empty());

    public Contexto {
        Objects.requireNonNull(edad, "edad");
        Objects.requireNonNull(gestion, "gestion");
        Objects.requireNonNull(conEquipoDeOrientacion, "conEquipoDeOrientacion");
    }
}
