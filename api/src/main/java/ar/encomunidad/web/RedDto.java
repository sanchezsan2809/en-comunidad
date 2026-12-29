package ar.encomunidad.web;

import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Precision;
import ar.encomunidad.red.Efector;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.RedCercana;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Schema(name = "Red")
record RedDto(
        @Schema(nullable = true, description = "null en la red de un territorio") InstitucionDto origen,
        AlcanceDto alcance,
        @Schema(description = "Se devuelve siempre completa: no la afectan el alcance ni los filtros")
        RedEsencialDto redEsencial,
        List<EfectorDto> efectores) {

    @Schema(name = "Alcance")
    record AlcanceDto(
            @Schema(allowableValues = {"localidad", "radio", "partido"}) String tipo,
            @Schema(nullable = true) String localidad,
            @Schema(nullable = true) Integer radioKm) {

        static AlcanceDto localidad(Localidad localidad) {
            return new AlcanceDto("localidad", localidad.nombre(), null);
        }

        static AlcanceDto radio(int km) {
            return new AlcanceDto("radio", null, km);
        }

        static AlcanceDto partido() {
            return new AlcanceDto("partido", null, null);
        }
    }

    @Schema(name = "RedEsencial")
    record RedEsencialDto(
            @Schema(description = "Las sedes más cercanas al origen en al menos una de sus funciones siempre visibles")
            List<EfectorDto> principales,
            List<EfectorDto> otrasSedes) {
    }

    @Schema(name = "Efector")
    record EfectorDto(
            InstitucionDto institucion,
            @Schema(nullable = true, description = "En línea recta. null si falta alguna de las dos ubicaciones")
            Long distanciaMetros,
            @Schema(description = "true si alguno de los dos puntos es una referencia cercana")
            boolean distanciaAproximada) {
    }

    /** @param fichas las que se usaron para armar la red, por id. Pedirlas de a una sería una consulta por efector */
    static RedDto de(Optional<Ficha> origen, AlcanceDto alcance, RedCercana red, Map<String, Ficha> fichas) {
        boolean origenAproximado = origen.map(RedDto::esReferencia).orElse(false);
        return new RedDto(origen.map(InstitucionDto::de).orElse(null), alcance,
                new RedEsencialDto(efectores(red.principales(), origenAproximado, fichas),
                        efectores(red.otrasSedes(), origenAproximado, fichas)),
                efectores(red.efectores(), origenAproximado, fichas));
    }

    private static List<EfectorDto> efectores(List<Efector> efectores, boolean origenAproximado,
            Map<String, Ficha> fichas) {
        return efectores.stream().map(e -> {
            Ficha ficha = fichas.get(e.institucion().id());
            boolean medida = e.distanciaKm().isPresent();
            return new EfectorDto(InstitucionDto.de(ficha),
                    medida ? Math.round(e.distanciaKm().getAsDouble() * 1000) : null,
                    medida && (origenAproximado || esReferencia(ficha)));
        }).toList();
    }

    private static boolean esReferencia(Ficha ficha) {
        return ficha.precision().filter(Precision.REFERENCIA::equals).isPresent();
    }
}
