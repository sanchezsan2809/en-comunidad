package ar.encomunidad.web;

import ar.encomunidad.directorio.Organismo;
import ar.encomunidad.directorio.Relevamiento;
import ar.encomunidad.directorio.Relevamiento.EstadoEnLocalidad;
import ar.encomunidad.directorio.Relevamiento.FuncionRelevada;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.Necesidad;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

@Schema(name = "Relevamiento")
record RelevamientoDto(
        @Schema(nullable = true, description = "null si es de todo el partido") String localidad,
        int fichas,
        int sinCoordenadas,
        @Schema(description = "Todas, también las que dan cero. Una ficha puede contar en varias") List<ConteoDto> necesidades,
        List<FuncionRelevadaDto> funciones) {

    @Schema(name = "Conteo")
    record ConteoDto(Necesidad necesidad, int fichas) {
    }

    @Schema(name = "FuncionRelevada")
    record FuncionRelevadaDto(
            FuncionDto funcion,
            @Schema(description = "true si se cumple para todo el partido") boolean distrital,
            List<QuienDto> instituciones,
            @Schema(description = "Uno por localidad o, si es distrital, uno solo") List<EstadoDto> estados) {

        static FuncionRelevadaDto de(FuncionRelevada f) {
            return new FuncionRelevadaDto(FuncionDto.de(f.funcion()), f.funcion().distrital(),
                    f.quienes().stream().map(QuienDto::de).sorted(OrdenAlfabetico.por(QuienDto::nombre)).toList(),
                    f.estados().stream().map(EstadoDto::de)
                            .sorted(Comparator.comparing(EstadoDto::localidad,
                                    Comparator.nullsFirst(OrdenAlfabetico.por(Function.identity()))))
                            .toList());
        }
    }

    @Schema(name = "QuienCumple")
    record QuienDto(
            String id,
            String nombre,
            @Schema(description = "Las localidades que atiende. Vacío si no está informado: no significa «todo Pilar»")
            List<String> territorio) {

        static QuienDto de(Organismo o) {
            Institucion i = o.ficha().institucion();
            return new QuienDto(i.id(), i.nombre(), o.cobertura().localidades().stream().map(Localidad::nombre)
                    .sorted(OrdenAlfabetico.por(Function.identity())).toList());
        }
    }

    @Schema(name = "EstadoDeFuncion")
    record EstadoDto(
            @Schema(nullable = true, description = "null si la función es distrital") String localidad,
            Relevamiento.Estado estado,
            @Schema(nullable = true, description = "A quién se recurre mientras falte cargarla") FuncionDto respaldo) {

        static EstadoDto de(EstadoEnLocalidad e) {
            return new EstadoDto(e.localidad().map(Localidad::nombre).orElse(null), e.estado(),
                    e.respaldo().map(FuncionDto::de).orElse(null));
        }
    }

    static RelevamientoDto de(String localidad, Relevamiento r) {
        return new RelevamientoDto(localidad, r.fichas(), r.sinCoordenadas(),
                r.porNecesidad().entrySet().stream().map(e -> new ConteoDto(e.getKey(), e.getValue())).toList(),
                r.funciones().stream().map(FuncionRelevadaDto::de)
                        .sorted(OrdenAlfabetico.por(f -> f.funcion().nombre())).toList());
    }
}
