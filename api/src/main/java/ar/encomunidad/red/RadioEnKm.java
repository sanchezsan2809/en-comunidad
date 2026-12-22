package ar.encomunidad.red;

import java.util.Objects;

/** Círculo en línea recta alrededor de un punto. Deja afuera las sedes sin coordenadas. */
public record RadioEnKm(Coordenada centro, double km) implements Alcance {

    public RadioEnKm {
        Objects.requireNonNull(centro, "centro");
        if (!(km > 0)) {
            throw new IllegalArgumentException("El radio debe ser mayor que cero");
        }
    }

    /** @throws IllegalArgumentException si la institución no tiene coordenadas confirmadas */
    public static RadioEnKm alrededorDe(Institucion origen, double km) {
        return new RadioEnKm(origen.punto().orElseThrow(() -> new IllegalArgumentException(
                "No se puede medir desde \"" + origen.nombre() + "\": su sede no tiene coordenadas")), km);
    }

    @Override
    public boolean incluye(Institucion candidata) {
        return candidata.punto().map(p -> centro.distanciaKm(p) <= km).orElse(false);
    }
}
