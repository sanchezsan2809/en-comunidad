package ar.encomunidad.web;

import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.red.Localidad;
import io.swagger.v3.oas.annotations.media.Schema;
import java.net.URI;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/** Todo lo publicable de una institución. Es la única respuesta que incluye contactos. */
@Schema(name = "Ficha")
record FichaDto(
        InstitucionDto institucion,
        @Schema(description = "Respaldo general de la ficha. El de cada dato va en el dato") List<FuenteDto> fuentes,
        @Schema(nullable = true, example = "2026-11-24",
                description = "Última revisión de documentos, AAAA o AAAA-MM-DD. No confirma los datos") String revisada,
        @Schema(description = "Agrupados por campo. Los campos sin datos no figuran") List<GrupoDto> datos,
        @Schema(description = "Qué funciones cumple, por nombre. Las descartadas van al final") List<CoberturaDto> coberturas) {

    @Schema(name = "Cobertura")
    record CoberturaDto(
            FuncionDto funcion,
            @Schema(description = "Vacía si el territorio no está informado. No significa «todo Pilar»") List<String> localidades,
            @Schema(description = "null si no se sabe de dónde sale", types = {"object", "null"}) FuenteDto fuente,
            VigenciaDto vigencia) {

        static CoberturaDto de(Cobertura c) {
            return new CoberturaDto(FuncionDto.de(c.funcion()),
                    c.localidades().stream().map(Localidad::nombre).sorted(OrdenAlfabetico.por(Function.identity())).toList(),
                    c.fuente().map(FuenteDto::de).orElse(null), VigenciaDto.de(c.vigencia()));
        }
    }

    @Schema(name = "GrupoDeDatos")
    record GrupoDto(
            Campo campo,
            @Schema(description = "true si las fuentes informan valores distintos de un campo que debería tener uno solo. "
                    + "En DIRECCION también se compara la dirección de la institución") boolean fuentesDifieren,
            List<DatoDto> valores) {
    }

    @Schema(name = "Dato")
    record DatoDto(
            @Schema(description = "Para señalarlo en una propuesta") UUID id,
            String valor,
            @Schema(nullable = true, description = "null si no se sabe de dónde sale") FuenteDto fuente,
            VigenciaDto vigencia,
            @Schema(nullable = true, description = "Lo que la fuente advierte sobre el valor") String aclaracion) {

        static DatoDto de(Dato dato) {
            return new DatoDto(dato.id(), dato.valor(), dato.fuente().map(FuenteDto::de).orElse(null),
                    VigenciaDto.de(dato.vigencia()), dato.aclaracion().orElse(null));
        }
    }

    @Schema(name = "Fuente")
    record FuenteDto(
            String nombre,
            @Schema(nullable = true, description = "Siempre http o https") String enlace,
            @Schema(nullable = true, example = "2024", description = "AAAA o AAAA-MM-DD. null si la fuente no la informa") String fecha) {

        static FuenteDto de(Fuente fuente) {
            return new FuenteDto(fuente.nombre(), fuente.enlace().map(URI::toString).orElse(null),
                    fuente.fecha().map(Fecha::iso).orElse(null));
        }
    }

    @Schema(name = "Vigencia")
    record VigenciaDto(
            Vigencia.Estado estado,
            @Schema(nullable = true, example = "2026-12-01",
                    description = "Cuándo se confirmó o se descartó, AAAA o AAAA-MM-DD. null si no se sabe") String desde) {

        static VigenciaDto de(Vigencia vigencia) {
            return new VigenciaDto(vigencia.estado(), vigencia.desde().map(Fecha::iso).orElse(null));
        }
    }

    static FichaDto de(Ficha ficha) {
        List<GrupoDto> grupos = Arrays.stream(Campo.values())
                .map(campo -> new GrupoDto(campo, ficha.fuentesDifieren(campo),
                        ficha.datos().stream().filter(d -> d.campo() == campo).map(DatoDto::de).toList()))
                .filter(grupo -> !grupo.valores().isEmpty())
                .toList();
        return new FichaDto(InstitucionDto.de(ficha), ficha.fuentes().stream().map(FuenteDto::de).toList(),
                ficha.revisada().map(Fecha::iso).orElse(null), grupos,
                ficha.coberturas().stream().sorted(Comparator.comparing((Cobertura c) -> !c.estaVigente())
                        .thenComparing(OrdenAlfabetico.por(c -> c.funcion().nombre()))).map(CoberturaDto::de).toList());
    }
}
