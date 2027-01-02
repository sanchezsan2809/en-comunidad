package ar.encomunidad.web;

import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Relevamiento;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Instituciones")
class RelevamientoController {

    private final Directorio directorio;
    private final LectorDeParametros parametros;

    RelevamientoController(Directorio directorio, LectorDeParametros parametros) {
        this.directorio = directorio;
        this.parametros = parametros;
    }

    @GetMapping("/relevamiento")
    @Operation(summary = "Qué falta relevar", description = "Cuenta fichas, no consultas. Un cero significa que falta "
            + "cargar, no que el servicio no exista. Sin localidad, abarca todo el partido. No incluye contactos.")
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ErrorDeParametros
    RelevamientoDto relevamiento(@RequestParam(required = false) String localidad) {
        return RelevamientoDto.de(localidad, Relevamiento.de(directorio, parametros.localidad(localidad)));
    }
}
