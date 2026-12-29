package ar.encomunidad.web;

import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.red.Alcance;
import ar.encomunidad.red.ConsultaDeRed;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.MismaLocalidad;
import ar.encomunidad.red.Necesidad;
import ar.encomunidad.red.RadioEnKm;
import ar.encomunidad.red.TodoElPartido;
import ar.encomunidad.web.RedDto.AlcanceDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Instituciones")
class InstitucionesController {

    /** Decisión del Programa (RF-04), no una preferencia de quien consulta: por eso no es un parámetro. */
    private static final int RADIO_KM = 5;

    private final Directorio directorio;
    private final LectorDeParametros parametros;

    InstitucionesController(Directorio directorio, LectorDeParametros parametros) {
        this.directorio = directorio;
        this.parametros = parametros;
    }

    @GetMapping("/instituciones")
    @Operation(summary = "Buscar instituciones", description = "Ordenadas por nombre y sin paginación. "
            + "Con recursero y localidad, suma las sedes de otra localidad que ese recursero le asigna.")
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ErrorDeParametros
    InstitucionesDto buscar(
            @Parameter(description = "Texto, sin distinguir mayúsculas ni tildes. Mínimo 2 caracteres")
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String localidad,
            @RequestParam(required = false) String tipo,
            @Parameter(schema = @Schema(implementation = Necesidad.class))
            @RequestParam(required = false) String necesidad,
            @RequestParam(required = false) String recursero,
            @Parameter(description = "true: con coordenadas; false: sin coordenadas",
                    schema = @Schema(type = "boolean"))
            @RequestParam(required = false) String conPunto) {
        Predicate<Ficha> busqueda = parametros.busqueda(q);
        Alcance alcance = enTerritorio(parametros.localidad(localidad), parametros.recursero(recursero));
        Predicate<Institucion> filtro = parametros.filtro(tipo, necesidad, recursero).and(parametros.conPunto(conPunto));
        List<InstitucionDto> encontradas = directorio.fichas().stream()
                .filter(f -> alcance.incluye(f.institucion()) && filtro.test(f.institucion()))
                .filter(busqueda)
                .map(InstitucionDto::de)
                .sorted(OrdenAlfabetico.por(InstitucionDto::nombre))
                .toList();
        return new InstitucionesDto(encontradas.size(), encontradas);
    }

    @GetMapping("/instituciones/{id}")
    @Operation(summary = "Ver la ficha completa de una institución",
            description = "Única ruta con contactos. Cada dato lleva su fuente, su fecha y su vigencia.")
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ErrorDeInstitucion
    FichaDto ver(@PathVariable String id) {
        return FichaDto.de(ficha(id));
    }

    @GetMapping("/instituciones/{id}/red")
    @Operation(summary = "Red cercana de una institución",
            description = "Por distancia al origen. Los filtros solo se aplican a los efectores.")
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ErrorDeParametros
    @ErrorDeInstitucion
    @ApiResponse(responseCode = "422", description = "sede-sin-coordenadas",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    RedDto redDeUnaInstitucion(
            @PathVariable String id,
            @Parameter(description = "localidad: la del origen. radio: " + RADIO_KM + " km en línea recta",
                    schema = @Schema(allowableValues = {"localidad", "radio"}, defaultValue = "localidad"))
            @RequestParam(defaultValue = "localidad") String alcance,
            @RequestParam(required = false) String tipo,
            @Parameter(schema = @Schema(implementation = Necesidad.class))
            @RequestParam(required = false) String necesidad,
            @RequestParam(required = false) String recursero) {
        Ficha origen = ficha(id);
        Institucion institucion = origen.institucion();
        boolean esRadio = parametros.esRadio(alcance);
        Predicate<Institucion> filtro = parametros.filtro(tipo, necesidad, recursero);
        if (esRadio && institucion.punto().isEmpty()) {
            throw ErrorDeConsulta.sedeSinCoordenadas(institucion.nombre());
        }
        Alcance hasta = esRadio
                ? RadioEnKm.alrededorDe(institucion, RADIO_KM)
                : new MismaLocalidad(institucion.localidad(), parametros.recursero(recursero));
        Map<String, Ficha> fichas = fichas();
        return RedDto.de(Optional.of(origen),
                esRadio ? AlcanceDto.radio(RADIO_KM) : AlcanceDto.localidad(institucion.localidad()),
                consulta(fichas).desde(institucion, hasta, filtro), fichas);
    }

    @GetMapping("/red")
    @Operation(summary = "Red de un territorio", description = "Sin origen ni distancias. "
            + "Sin localidad, abarca todo el partido. Los filtros solo se aplican a los efectores.")
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ErrorDeParametros
    RedDto redDeUnTerritorio(
            @RequestParam(required = false) String localidad,
            @RequestParam(required = false) String tipo,
            @Parameter(schema = @Schema(implementation = Necesidad.class))
            @RequestParam(required = false) String necesidad,
            @RequestParam(required = false) String recursero) {
        Optional<Localidad> territorio = parametros.localidad(localidad);
        Alcance alcance = enTerritorio(territorio, parametros.recursero(recursero));
        Map<String, Ficha> fichas = fichas();
        return RedDto.de(Optional.empty(),
                territorio.map(AlcanceDto::localidad).orElseGet(AlcanceDto::partido),
                consulta(fichas).explorar(alcance, parametros.filtro(tipo, necesidad, recursero)), fichas);
    }

    private static Alcance enTerritorio(Optional<Localidad> localidad, Optional<String> recursero) {
        return localidad.<Alcance>map(l -> new MismaLocalidad(l, recursero)).orElseGet(TodoElPartido::new);
    }

    private Map<String, Ficha> fichas() {
        return directorio.fichas().stream().collect(Collectors.toMap(f -> f.institucion().id(), f -> f,
                (a, b) -> a, LinkedHashMap::new));
    }

    private static ConsultaDeRed consulta(Map<String, Ficha> fichas) {
        return new ConsultaDeRed(fichas.values().stream().map(Ficha::institucion).toList());
    }

    private Ficha ficha(String id) {
        return directorio.porId(id).orElseThrow(() -> ErrorDeConsulta.institucionInexistente(id));
    }
}
