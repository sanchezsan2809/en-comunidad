package ar.encomunidad.web;

import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.recorridos.Contexto;
import ar.encomunidad.recorridos.Edad;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Optional;
import java.util.OptionalInt;

/** Va en el cuerpo y no en la dirección, que queda en historiales y registros (ADR 12). No admite texto libre. */
@Schema(name = ConsultaDeRecorridoDto.NOMBRE, requiredProperties = {"situacion", "escuela"})
record ConsultaDeRecorridoDto(
        @Schema(description = "Código de la situación") String situacion,
        @Schema(description = "Id de la institución desde la que se consulta") String escuela,
        @Schema(description = "Sin versión, la publicada. Si no hay, y solo para quien revisa, el último borrador") Integer version,
        ContextoDto contexto) {

    static final String NOMBRE = "ConsultaDeRecorrido";

    @Schema(name = ContextoDto.NOMBRE, description = "Todo es opcional: lo que falta es «no lo sé»")
    record ContextoDto(Edad edad, Gestion gestion, Boolean conEquipoDeOrientacion) {

        static final String NOMBRE = "ContextoDeRecorrido";
    }

    void exigirCompleta() {
        if (situacion == null || escuela == null) {
            throw ErrorDeConsulta.datoInvalido("Falta elegir la escuela o la situación.");
        }
    }

    OptionalInt versionPedida() {
        return version == null ? OptionalInt.empty() : OptionalInt.of(version);
    }

    Contexto aContexto() {
        return contexto == null ? Contexto.SIN_RESPUESTAS : new Contexto(Optional.ofNullable(contexto.edad),
                Optional.ofNullable(contexto.gestion), Optional.ofNullable(contexto.conEquipoDeOrientacion));
    }

    /** Spring escribe el cuerpo en el registro si se sube su nivel de detalle. */
    @Override
    public String toString() {
        return NOMBRE;
    }
}
