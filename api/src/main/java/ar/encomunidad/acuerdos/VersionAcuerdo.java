package ar.encomunidad.acuerdos;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Lo acordado. No se edita: para cambiarlo se propone otra versión.
 *
 * @param numero      desde 1, en el orden en que se propusieron
 * @param proposito   vacío solo si se borraron los textos
 * @param vencimiento el último día en que vale. Vacío si no vence
 */
public record VersionAcuerdo(int numero, Optional<String> proposito, Optional<LocalDate> vencimiento, Estado estado,
        UUID creadaPor, Instant creada, List<Conformidad> conformidades) {

    /** «Vencida» no es un estado: depende del día en que se mira. */
    public enum Estado {
        PENDIENTE,
        VIGENTE,
        RECHAZADA,
        REEMPLAZADA
    }

    public VersionAcuerdo {
        proposito = proposito.map(p -> Texto.limpiar("el propósito", p, Texto.LARGO));
        Objects.requireNonNull(vencimiento);
        Objects.requireNonNull(estado);
        Objects.requireNonNull(creadaPor);
        Objects.requireNonNull(creada);
        conformidades = List.copyOf(conformidades);
        if (conformidades.stream().map(Conformidad::institucion).distinct().count() < conformidades.size()) {
            throw new IllegalArgumentException("una conformidad por institución");
        }
    }

    public boolean vencida(LocalDate hoy) {
        return vencimiento.filter(v -> v.isBefore(hoy)).isPresent();
    }

    public Optional<Conformidad> conformidadDe(UUID institucion) {
        return conformidades.stream().filter(c -> c.institucion().equals(institucion)).findFirst();
    }

    VersionAcuerdo en(Estado otro) {
        return new VersionAcuerdo(numero, proposito, vencimiento, otro, creadaPor, creada, conformidades);
    }

    VersionAcuerdo con(List<Conformidad> otras) {
        return new VersionAcuerdo(numero, proposito, vencimiento, estado, creadaPor, creada, otras);
    }

    VersionAcuerdo sinTexto() {
        return new VersionAcuerdo(numero, Optional.empty(), vencimiento, estado, creadaPor, creada, conformidades);
    }
}
