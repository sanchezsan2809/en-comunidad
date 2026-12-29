package ar.encomunidad.red;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Arma la red de articulación de una institución o de un territorio.
 *
 * <p>La red esencial se devuelve siempre completa: ni el alcance ni los filtros la ocultan (RF-07).
 */
public final class ConsultaDeRed {

    private final List<Institucion> directorio;

    public ConsultaDeRed(Collection<Institucion> directorio) {
        this.directorio = List.copyOf(directorio);
    }

    /** Red de una institución. El origen no aparece entre los efectores. */
    public RedCercana desde(Institucion origen, Alcance alcance, Predicate<Institucion> filtro) {
        return armar(Optional.of(Objects.requireNonNull(origen, "origen")), alcance, filtro);
    }

    /** Red de un territorio, sin institución de partida ni distancias. */
    public RedCercana explorar(Alcance alcance, Predicate<Institucion> filtro) {
        return armar(Optional.empty(), alcance, filtro);
    }

    private RedCercana armar(Optional<Institucion> origen, Alcance alcance, Predicate<Institucion> filtro) {
        List<Efector> principales = new ArrayList<>();
        List<Efector> otrasSedes = new ArrayList<>();
        Set<String> vistas = new HashSet<>();
        for (Efector e : ordenados(origen, Institucion::esEsencial)) {
            List<String> esenciales = e.institucion().funciones().stream()
                    .filter(Funcion::siempreVisible).map(Funcion::codigo).toList();
            // Basta con ser la primera en una función. addAll las anota todas y avisa si alguna era nueva.
            (vistas.addAll(esenciales) ? principales : otrasSedes).add(e);
        }

        Predicate<Institucion> esOrigen = i -> origen.map(o -> o.id().equals(i.id())).orElse(false);
        List<Efector> efectores = ordenados(origen, i ->
                !i.esEsencial() && !esOrigen.test(i) && alcance.incluye(i) && filtro.test(i));

        return new RedCercana(principales, otrasSedes, efectores);
    }

    /** Por distancia, con las sedes sin medir al final; a igual distancia, por nombre. */
    private List<Efector> ordenados(Optional<Institucion> origen, Predicate<Institucion> condicion) {
        Collator alfabetico = Collator.getInstance(Locale.of("es", "AR"));
        return directorio.stream()
                .filter(condicion)
                .map(i -> new Efector(i, origen.map(o -> o.distanciaKm(i)).orElse(OptionalDouble.empty())))
                .sorted(Comparator
                        .comparingDouble((Efector e) -> e.distanciaKm().orElse(Double.POSITIVE_INFINITY))
                        .thenComparing(e -> e.institucion().nombre(), alfabetico))
                .toList();
    }
}
