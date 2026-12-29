package ar.encomunidad.red;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * Institución tal como la necesita la consulta de red.
 *
 * @param punto       vacío cuando la sede no tiene coordenadas confirmadas
 * @param funciones   las que cumple en la red
 * @param recurseros  recursero que la incluye y localidades que ese recursero le asigna
 */
public record Institucion(
        String id,
        String nombre,
        Localidad localidad,
        TipoInstitucion tipo,
        Optional<Coordenada> punto,
        Set<Funcion> funciones,
        Set<Necesidad> necesidades,
        Map<String, Set<Localidad>> recurseros) {

    public Institucion {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nombre, "nombre");
        Objects.requireNonNull(localidad, "localidad");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(punto, "punto");
        funciones = Set.copyOf(funciones);
        necesidades = Set.copyOf(necesidades);
        recurseros = Map.copyOf(recurseros);
    }

    /** Si alguna de sus funciones se muestra siempre. */
    public boolean esEsencial() {
        return funciones.stream().anyMatch(Funcion::siempreVisible);
    }

    /** Vacía si falta alguna de las dos sedes: nunca se inventa una distancia. */
    public OptionalDouble distanciaKm(Institucion otra) {
        if (punto.isEmpty() || otra.punto.isEmpty()) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(punto.get().distanciaKm(otra.punto.get()));
    }
}
