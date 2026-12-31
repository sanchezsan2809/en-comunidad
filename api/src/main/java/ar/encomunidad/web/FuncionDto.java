package ar.encomunidad.web;

import ar.encomunidad.red.Funcion;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.stream.Stream;

@Schema(name = "Funcion")
record FuncionDto(
        @Schema(example = "desarrollo-social") String codigo,
        String nombre,
        @Schema(description = "true si quienes la cumplen se muestran en todas las consultas") boolean siempreVisible) {

    static FuncionDto de(Funcion f) {
        return new FuncionDto(f.codigo(), f.nombre(), f.siempreVisible());
    }

    /** Sin repetir y por nombre. */
    static List<FuncionDto> de(Stream<Funcion> funciones) {
        return funciones.distinct()
                .map(FuncionDto::de)
                .sorted(OrdenAlfabetico.por(FuncionDto::nombre))
                .toList();
    }
}
