package ar.encomunidad.web;

import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.recorridos.Condicion;
import ar.encomunidad.recorridos.Edad;
import ar.encomunidad.recorridos.EstadoDeRecorrido;
import ar.encomunidad.recorridos.Organismo;
import ar.encomunidad.recorridos.Paso;
import ar.encomunidad.recorridos.Pregunta;
import ar.encomunidad.recorridos.Recorrido;
import ar.encomunidad.recorridos.RecorridoLocal.PasoLocal;
import ar.encomunidad.recorridos.RecorridoLocal;
import ar.encomunidad.recorridos.Resolucion;
import ar.encomunidad.recorridos.Validacion;
import ar.encomunidad.web.FichaDto.CoberturaDto;
import ar.encomunidad.web.FichaDto.FuenteDto;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/** Sin contactos: para eso está la ficha de cada organismo. */
@Schema(name = "Recorrido")
record RecorridoDto(
        SituacionDto situacion,
        FuenteDto fuente,
        @Schema(nullable = true, description = "Cargo de quien lo validó. null en un borrador") String validadoPor,
        @Schema(nullable = true) LocalDate validado,
        @Schema(description = "A tener en cuenta en todos los pasos") List<CuidadoDto> cuidados,
        @Schema(description = "Solo los que corresponden a lo contestado. El orden es orientativo") List<PasoDto> pasos) {

    @Schema(name = "Situacion")
    record SituacionDto(
            @Schema(example = "consumo-problematico") String codigo,
            String nombre,
            @Schema(nullable = true, description = "Qué no cubre") String aclaracion,
            int version,
            @Schema(description = "Un BORRADOR no está validado: no se puede usar para actuar") EstadoDeRecorrido estado) {

        static SituacionDto de(Recorrido r) {
            return new SituacionDto(r.situacion().codigo(), r.situacion().nombre(), r.situacion().aclaracion().orElse(null),
                    r.version(), r.estado());
        }
    }

    @Schema(name = "Situaciones")
    record Lista(List<SituacionDto> situaciones) {
    }

    @Schema(name = "Cuidado")
    record CuidadoDto(String texto, @Schema(description = "La impresa en la fuente") int pagina) {
    }

    @Schema(name = "Paso")
    record PasoDto(
            @Schema(description = "En el recorrido completo: si hay pasos que no corresponden, se saltea su número") int orden,
            String accion,
            @Schema(description = "La impresa en la fuente") int pagina,
            CondicionDto condicion,
            @Schema(description = "Lo que no se contestó y decide si el paso corresponde. Vacía si corresponde") List<Pregunta> dependeDe,
            @Schema(description = "Qué conviene saber antes de llamar. No se carga en la aplicación") List<String> tenerAMano,
            @Schema(description = "null si el paso no pide recurrir a nadie", types = {"object", "null"}) ResolucionDto resolucion) {

        static PasoDto de(PasoLocal local) {
            Paso p = local.paso();
            return new PasoDto(p.orden(), p.accion(), p.pagina(), CondicionDto.de(p.condicion()),
                    List.copyOf(local.dependeDe()), p.tenerAMano(), local.resolucion().map(ResolucionDto::de).orElse(null));
        }
    }

    @Schema(name = "Condicion", description = "Cuándo corresponde el paso. Lo que es null admite cualquier caso")
    record CondicionDto(
            @Schema(nullable = true) Edad edad,
            @Schema(nullable = true) Gestion gestion,
            @Schema(nullable = true) Boolean conEquipoDeOrientacion) {

        static CondicionDto de(Condicion c) {
            return new CondicionDto(c.edad().orElse(null), c.gestion().orElse(null), c.conEquipoDeOrientacion().orElse(null));
        }
    }

    @Schema(name = "Resolucion")
    record ResolucionDto(
            @Schema(description = """
                    EN_LA_LOCALIDAD: atienden la localidad de la escuela. SIN_TERRITORIO: cumplen la función, y hay que confirmar \
                    si atienden esa localidad. POR_RESPALDO: nadie cumple la función ahí, y estos cumplen la que la reemplaza. \
                    FALTA_CARGAR: el directorio no tiene a nadie""") Resolucion.Resultado resultado,
            @Schema(description = "La que pide el paso") FuncionDto funcion,
            @Schema(description = "Vacía solo en FALTA_CARGAR") List<OrganismoDto> organismos) {

        static ResolucionDto de(Resolucion r) {
            return new ResolucionDto(r.resultado(), FuncionDto.de(r.funcion()), r.organismos().stream().map(OrganismoDto::de)
                    .sorted(OrdenAlfabetico.por(o -> o.institucion().nombre())).toList());
        }
    }

    @Schema(name = "Organismo")
    record OrganismoDto(
            InstitucionDto institucion,
            @Schema(description = "Qué función cumple y para qué localidades. En POR_RESPALDO, la función es la de respaldo")
            CoberturaDto cobertura) {

        static OrganismoDto de(Organismo o) {
            return new OrganismoDto(InstitucionDto.de(o.ficha()), CoberturaDto.de(o.cobertura()));
        }
    }

    static RecorridoDto de(RecorridoLocal local) {
        Recorrido r = local.recorrido();
        return new RecorridoDto(SituacionDto.de(r), FuenteDto.de(r.fuente()), r.validacion().map(Validacion::cargo).orElse(null),
                r.validacion().map(Validacion::fecha).orElse(null),
                r.cuidados().stream().map(c -> new CuidadoDto(c.texto(), c.pagina())).toList(),
                local.pasos().stream().map(PasoDto::de).toList());
    }
}
