package ar.encomunidad.web;

import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.Necesidad;
import ar.encomunidad.red.ServicioEsencial;
import ar.encomunidad.web.CatalogosDto.NecesidadDto;
import ar.encomunidad.web.CatalogosDto.RecurseroDto;
import ar.encomunidad.web.LocalidadesDto.LocalidadDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Catálogos")
class CatalogosController {

    private final Directorio directorio;

    CatalogosController(Directorio directorio) {
        this.directorio = directorio;
    }

    @GetMapping("/catalogos")
    @Operation(summary = "Valores posibles de los filtros")
    CatalogosDto catalogos() {
        return new CatalogosDto(
                ordenados(directorio.localidades().stream().map(Localidad::nombre)),
                ordenados(instituciones().map(i -> i.tipo().nombre())),
                Arrays.stream(Necesidad.values()).map(n -> new NecesidadDto(n.name(), n.etiqueta())).toList(),
                directorio.recurseros().stream()
                        .map(r -> new RecurseroDto(r.clave(), r.nombre(),
                                r.anio().isPresent() ? r.anio().getAsInt() : null))
                        .toList(),
                ordenados(instituciones().flatMap(i -> i.familiaEsencial().stream()).map(ServicioEsencial::nombre)));
    }

    @GetMapping("/localidades")
    @Operation(summary = "Perímetros de las localidades",
            description = "FeatureCollection GeoJSON, ordenada por nombre. Los perímetros son orientativos.")
    LocalidadesDto localidades() {
        return LocalidadesDto.de(directorio.localidades().stream()
                .sorted(OrdenAlfabetico.por(Localidad::nombre))
                .map(l -> LocalidadDto.de(l, directorio.perimetro(l)))
                .toList());
    }

    private Stream<Institucion> instituciones() {
        return directorio.fichas().stream().map(Ficha::institucion);
    }

    private static List<String> ordenados(Stream<String> nombres) {
        return nombres.distinct().sorted(OrdenAlfabetico.por(Function.identity())).toList();
    }
}
