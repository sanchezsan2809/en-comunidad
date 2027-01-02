package ar.encomunidad.directorio;

import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.Necesidad;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Qué tiene cargado el directorio y qué le falta, en una localidad o en todo el partido. Habla de las fichas: un cero no
 * dice que el servicio no exista.
 *
 * @param porNecesidad todas, también las que dan cero. Una ficha puede contar en varias
 * @param funciones    todas las del catálogo
 */
public record Relevamiento(int fichas, int sinCoordenadas, Map<Necesidad, Integer> porNecesidad,
        List<FuncionRelevada> funciones) {

    public enum Estado {
        /** Una cobertura vigente incluye la localidad. Si la función es distrital, alcanza con que alguien la cumpla. */
        CUBIERTA,
        /** Alguien la cumple, pero no se sabe para qué localidades. */
        SIN_TERRITORIO,
        /** No figura quién la cumple. */
        SIN_CARGAR
    }

    /**
     * @param quienes la cumplen. Si se pidió una localidad, los que la atienden y los que no informan su territorio
     * @param estados uno por localidad. Si la función es distrital, uno solo para todo el partido
     */
    public record FuncionRelevada(Funcion funcion, List<Organismo> quienes, List<EstadoEnLocalidad> estados) {
    }

    /**
     * @param localidad vacía si vale para todo el partido
     * @param respaldo  a quién se recurre mientras falte. Vacío si no falta o si tampoco figura quién cumple el respaldo
     */
    public record EstadoEnLocalidad(Optional<Localidad> localidad, Estado estado, Optional<Funcion> respaldo) {
    }

    /** @param localidad vacía para todo el partido */
    public static Relevamiento de(Directorio directorio, Optional<Localidad> localidad) {
        List<Ficha> todas = directorio.fichas();
        List<Ficha> fichas = todas.stream()
                .filter(f -> localidad.isEmpty() || f.institucion().localidad().equals(localidad.get())).toList();
        Map<Necesidad, Integer> porNecesidad = new EnumMap<>(Necesidad.class);
        Arrays.stream(Necesidad.values()).forEach(n -> porNecesidad.put(n, 0));
        fichas.forEach(f -> f.institucion().necesidades().forEach(n -> porNecesidad.merge(n, 1, Integer::sum)));

        // Quien cumple una función puede tener su sede en otra localidad: se busca en todas las fichas.
        QuienesCumplen quienes = new QuienesCumplen(todas);
        List<Localidad> localidades = localidad.map(List::of).orElseGet(directorio::localidades);
        return new Relevamiento(fichas.size(), (int) fichas.stream().filter(f -> f.institucion().punto().isEmpty()).count(),
                porNecesidad, directorio.funciones().stream()
                        .map(f -> f.distrital() ? distrital(f, quienes)
                                : porLocalidad(f, directorio.respaldo(f), localidades, localidad, quienes))
                        .toList());
    }

    private static FuncionRelevada distrital(Funcion funcion, QuienesCumplen quienes) {
        List<Organismo> todos = quienes.la(funcion);
        return new FuncionRelevada(funcion, todos, List.of(new EstadoEnLocalidad(Optional.empty(),
                todos.isEmpty() ? Estado.SIN_CARGAR : Estado.CUBIERTA, Optional.empty())));
    }

    private static FuncionRelevada porLocalidad(Funcion funcion, Optional<Funcion> respaldo, List<Localidad> localidades,
            Optional<Localidad> pedida, QuienesCumplen quienes) {
        return new FuncionRelevada(funcion,
                quienes.la(funcion).stream().filter(o -> pedida.isEmpty() || !o.cobertura().territorioInformado()
                        || o.cobertura().atiende(pedida.get())).toList(),
                localidades.stream().map(l -> estado(funcion, respaldo, l, quienes)).toList());
    }

    private static EstadoEnLocalidad estado(Funcion funcion, Optional<Funcion> respaldo, Localidad localidad,
            QuienesCumplen quienes) {
        if (!quienes.enLaLocalidad(funcion, localidad).isEmpty()) {
            return new EstadoEnLocalidad(Optional.of(localidad), Estado.CUBIERTA, Optional.empty());
        }
        if (!quienes.sinTerritorio(funcion).isEmpty()) {
            return new EstadoEnLocalidad(Optional.of(localidad), Estado.SIN_TERRITORIO, Optional.empty());
        }
        return new EstadoEnLocalidad(Optional.of(localidad), Estado.SIN_CARGAR, respaldo.filter(
                r -> !quienes.enLaLocalidad(r, localidad).isEmpty() || !quienes.sinTerritorio(r).isEmpty()));
    }
}
