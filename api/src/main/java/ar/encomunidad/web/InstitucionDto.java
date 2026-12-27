package ar.encomunidad.web;

import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.directorio.Precision;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Necesidad;
import ar.encomunidad.red.ServicioEsencial;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** Datos generales de una institución. Los contactos van solo en {@link FichaDto}. */
@Schema(name = "Institucion")
record InstitucionDto(
        @Schema(description = "Identificador opaco: no asumir que es un número", example = "7") String id,
        String nombre,
        List<String> alias,
        String localidad,
        String tipo,
        @Schema(nullable = true) String direccion,
        @Schema(nullable = true, description = "null si la fuente no la informa") Gestion gestion,
        @Schema(nullable = true, description = "null si la sede no tiene coordenadas confirmadas") PuntoDto punto,
        @Schema(nullable = true, description = "Servicio de la red esencial al que pertenece") String servicioEsencial,
        List<Necesidad> necesidades) {

    @Schema(name = "Punto")
    record PuntoDto(double latitud, double longitud, @Schema(nullable = true) Precision precision) {
    }

    static InstitucionDto de(Ficha ficha) {
        Institucion i = ficha.institucion();
        return new InstitucionDto(i.id(), i.nombre(), ficha.alias(), i.localidad().nombre(), i.tipo().nombre(),
                ficha.direccion().orElse(null),
                ficha.gestion().orElse(null),
                i.punto().map(p -> new PuntoDto(p.latitud(), p.longitud(), ficha.precision().orElse(null))).orElse(null),
                i.familiaEsencial().map(ServicioEsencial::nombre).orElse(null),
                i.necesidades().stream().sorted().toList());
    }
}
