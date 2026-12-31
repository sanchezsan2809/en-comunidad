package ar.encomunidad.acuerdos;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Lo que decidió una parte fuera de la aplicación, registrado por quien revisa.
 *
 * @param cargo de quien lo decidió. Vacío solo si se borraron los textos
 * @param fecha en que lo decidió, que puede ser anterior a la carga
 */
public record Constancia(UUID id, Optional<String> cargo, Medio medio, LocalDate fecha) {

    public enum Medio { NOTA, CORREO, REUNION }

    public Constancia {
        Objects.requireNonNull(id);
        cargo = cargo.map(c -> Texto.limpiar("el cargo de quien lo decidió", c, Texto.CORTO));
        if (medio == null) {
            throw AcuerdoRechazado.invalido("Falta elegir por qué medio lo comunicó.");
        }
        if (fecha == null) {
            throw AcuerdoRechazado.invalido("Falta la fecha en que lo decidió.");
        }
    }

    /** Una nueva, con todos sus datos. */
    public static Constancia nueva(String cargo, Medio medio, LocalDate fecha) {
        return new Constancia(UUID.randomUUID(), Optional.of(cargo == null ? "" : cargo), medio, fecha);
    }

    Constancia sinTexto() {
        return new Constancia(id, Optional.empty(), medio, fecha);
    }
}
