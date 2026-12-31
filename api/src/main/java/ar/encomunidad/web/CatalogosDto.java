package ar.encomunidad.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(name = "Catalogos")
record CatalogosDto(
        List<String> localidades,
        List<String> tipos,
        List<NecesidadDto> necesidades,
        List<RecurseroDto> recurseros,
        @Schema(description = "Las que cumple alguien") List<FuncionDto> funciones,
        @Schema(description = "Todas, para proponer que alguien las cumpla") List<FuncionDto> funcionesAsignables) {

    @Schema(name = "Necesidad")
    record NecesidadDto(String codigo, String nombre) {
    }

    @Schema(name = "Recursero")
    record RecurseroDto(
            String clave,
            String nombre,
            @Schema(nullable = true, description = "null si la guía no informa su fecha") Integer anio) {
    }
}
