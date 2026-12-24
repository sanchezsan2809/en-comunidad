package ar.encomunidad.web;

import ar.encomunidad.directorio.Perimetro;
import ar.encomunidad.red.Localidad;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Optional;

/** Localidades en GeoJSON (RFC 7946): por eso estos campos están en inglés. */
@Schema(name = "Localidades")
record LocalidadesDto(
        @Schema(allowableValues = "FeatureCollection") String type,
        List<LocalidadDto> features) {

    @Schema(name = "Localidad")
    record LocalidadDto(
            @Schema(allowableValues = "Feature") String type,
            PropiedadesDto properties,
            @Schema(nullable = true, description = "null si no se cargó el perímetro") GeometriaDto geometry) {

        static LocalidadDto de(Localidad localidad, Optional<Perimetro> perimetro) {
            return new LocalidadDto("Feature", new PropiedadesDto(localidad.nombre()),
                    perimetro.map(GeometriaDto::de).orElse(null));
        }
    }

    @Schema(name = "PropiedadesDeLocalidad")
    record PropiedadesDto(String nombre) {
    }

    @Schema(name = "Geometria")
    record GeometriaDto(
            @Schema(allowableValues = "MultiPolygon") String type,
            @Schema(description = "Polígonos, anillos y puntos [longitud, latitud]")
            List<List<List<List<Double>>>> coordinates) {

        /** Siempre MultiPolygon, aunque haya un solo polígono: quien lo lee tiene un único caso. */
        static GeometriaDto de(Perimetro perimetro) {
            return new GeometriaDto("MultiPolygon", perimetro.poligonos().stream()
                    .map(anillos -> anillos.stream()
                            .map(anillo -> anillo.stream().map(p -> List.of(p.longitud(), p.latitud())).toList())
                            .toList())
                    .toList());
        }
    }

    static LocalidadesDto de(List<LocalidadDto> localidades) {
        return new LocalidadesDto("FeatureCollection", localidades);
    }
}
