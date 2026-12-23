package ar.encomunidad.red;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * Institución tal como la necesita la consulta de red.
 *
 * @param punto            vacío cuando la sede no tiene coordenadas confirmadas
 * @param familiaEsencial  servicio de la red esencial al que pertenece, si corresponde
 * @param recurseros       recursero que la incluye y localidades que ese recursero le asigna
 */
public record Institucion(
        String id,
        String nombre,
        Localidad localidad,
        TipoInstitucion tipo,
        Optional<Coordenada> punto,
        Optional<ServicioEsencial> familiaEsencial,
        Set<Necesidad> necesidades,
        Map<String, Set<Localidad>> recurseros) {

    public Institucion {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nombre, "nombre");
        Objects.requireNonNull(localidad, "localidad");
        Objects.requireNonNull(tipo, "tipo");
        Objects.requireNonNull(punto, "punto");
        Objects.requireNonNull(familiaEsencial, "familiaEsencial");
        necesidades = Set.copyOf(necesidades);
        recurseros = Map.copyOf(recurseros);
    }

    public boolean esEsencial() {
        return familiaEsencial.isPresent();
    }

    /** Vacía si falta alguna de las dos sedes: nunca se inventa una distancia. */
    public OptionalDouble distanciaKm(Institucion otra) {
        if (punto.isEmpty() || otra.punto.isEmpty()) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(punto.get().distanciaKm(otra.punto.get()));
    }
}
