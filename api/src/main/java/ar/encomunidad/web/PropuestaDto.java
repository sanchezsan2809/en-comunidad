package ar.encomunidad.web;

import ar.encomunidad.directorio.Atributo;
import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.propuestas.Contenido.Alta;
import ar.encomunidad.propuestas.Contenido.AvisoDeDato;
import ar.encomunidad.propuestas.Contenido.Borrado;
import ar.encomunidad.propuestas.Contenido.CambioDeCobertura;
import ar.encomunidad.propuestas.Contenido.CorreccionDeAtributo;
import ar.encomunidad.propuestas.Contenido.CorreccionDeDato;
import ar.encomunidad.propuestas.EstadoDePropuesta;
import ar.encomunidad.propuestas.MotivoDeRechazo;
import ar.encomunidad.propuestas.Propuesta.Resolucion;
import ar.encomunidad.propuestas.Propuesta;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.web.FichaDto.FuenteDto;
import ar.encomunidad.web.UsuarioDto.Representada;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Los campos que no corresponden a la clase van en null. */
@Schema(name = "Propuesta")
record PropuestaDto(
        UUID id,
        Clase clase,
        EstadoDePropuesta estado,
        Instant creada,
        @Schema(description = "null en un alta", types = {"object", "null"}) Representada institucion,
        @Schema(nullable = true, description = "Solo en DATO y AVISO") Campo campo,
        @Schema(nullable = true, description = "Solo en ATRIBUTO") Atributo atributo,
        @Schema(nullable = true, description = "El dato que se reemplaza o que no funciona") UUID dato,
        @Schema(nullable = true, description = "Lo que se propone corregir, como estaba al enviarla") String anterior,
        @Schema(nullable = true, description = "Solo en DATO y ATRIBUTO") String valor,
        @Schema(description = "Solo en ALTA", types = {"object", "null"}) AltaDto alta,
        @Schema(description = "Solo en COBERTURA", types = {"object", "null"}) CoberturaPropuestaDto cobertura,
        @Schema(description = "null solo en BORRADA", types = {"object", "null"}) FuenteDto fuente,
        @Schema(nullable = true, description = "Lo que pidió quien revisa") String pedido,
        @Schema(nullable = true, description = "Lo que contestó quien la envió") String respuesta,
        @Schema(nullable = true, description = "Solo si se rechazó") MotivoDeRechazo motivo,
        @Schema(nullable = true, description = "Cuándo se aprobó o se rechazó") Instant resuelta,
        @Schema(description = "Se manda al resolverla, para no pisar lo que hizo otra persona") long version) {

    /** BORRADA: tenía datos de una persona y no queda nada de lo propuesto. No se puede enviar. */
    @Schema(name = "ClaseDePropuesta")
    enum Clase { ALTA, DATO, ATRIBUTO, AVISO, COBERTURA, BORRADA }

    @Schema(name = "AltaPropuesta")
    record AltaDto(String nombre, String localidad, String tipo, @Schema(nullable = true) String direccion,
            List<DatoPropuestoDto> datos,
            @Schema(description = "La función que cumple. null si no se sabe", types = {"object", "null"})
            CoberturaPropuestaDto cobertura) {
    }

    @Schema(name = "CoberturaPropuesta")
    record CoberturaPropuestaDto(
            @Schema(description = "Código de la función", example = "servicio-local") String funcion,
            @Schema(description = "Vacía si no se sabe. No significa «todo Pilar»") List<String> localidades,
            @Schema(description = "true si deja de cumplirla. En ALTA, siempre false") Boolean retira) {

        static CoberturaPropuestaDto de(CambioDeCobertura c) {
            return new CoberturaPropuestaDto(c.funcion(), c.localidades().stream().map(Localidad::nombre)
                    .sorted(OrdenAlfabetico.por(Function.identity())).toList(), c.retira());
        }

        CambioDeCobertura aContenido() {
            List<String> nombres = localidades == null ? List.of() : localidades;
            if (nombres.stream().anyMatch(n -> n == null || n.isBlank())) {
                throw ErrorDeConsulta.datoInvalido("Elegí las localidades de la lista.");
            }
            return new CambioDeCobertura(funcion, nombres.stream().map(Localidad::new).collect(Collectors.toSet()),
                    Boolean.TRUE.equals(retira));
        }
    }

    @Schema(name = "DatoPropuesto")
    record DatoPropuestoDto(Campo campo, String valor) {
    }

    @Schema(name = "Propuestas")
    record Lista(List<PropuestaDto> propuestas) {
    }

    /** @param ficha la de su institución. Vacía en un alta */
    static PropuestaDto de(Propuesta p, Optional<Ficha> ficha) {
        Representada institucion = ficha.map(f -> new Representada(f.institucion().id(), f.institucion().nombre())).orElse(null);
        return switch (p.contenido()) {
            case Alta a -> crear(p, Clase.ALTA, institucion, null, null, null, null, null,
                    new AltaDto(a.nombre(), a.localidad().nombre(), a.tipo().nombre(), a.direccion().orElse(null),
                            a.datos().entrySet().stream().sorted(Map.Entry.comparingByKey())
                                    .map(d -> new DatoPropuestoDto(d.getKey(), d.getValue())).toList(),
                            a.cobertura().map(CoberturaPropuestaDto::de).orElse(null)), null);
            case CorreccionDeDato c -> crear(p, Clase.DATO, institucion, c.campo(), null, c.reemplazaA().orElse(null),
                    c.reemplazaA().flatMap(id -> dato(id, ficha)).map(Dato::valor).orElse(null), c.valor(), null, null);
            case CorreccionDeAtributo c -> crear(p, Clase.ATRIBUTO, institucion, null, c.atributo(), null,
                    p.valorVisto().orElse(null), c.valor(), null, null);
            case CambioDeCobertura c -> crear(p, Clase.COBERTURA, institucion, null, null, null,
                    p.valorVisto().orElse(null), null, null, CoberturaPropuestaDto.de(c));
            case AvisoDeDato a -> {
                Optional<Dato> dato = dato(a.dato(), ficha);
                yield crear(p, Clase.AVISO, institucion, dato.map(Dato::campo).orElse(null), null, a.dato(),
                        dato.map(Dato::valor).orElse(null), null, null, null);
            }
            case Borrado b -> crear(p, Clase.BORRADA, institucion, null, null, null, null, null, null, null);
        };
    }

    private static Optional<Dato> dato(UUID id, Optional<Ficha> ficha) {
        return ficha.flatMap(f -> f.datos().stream().filter(d -> d.id().equals(id)).findFirst());
    }

    private static PropuestaDto crear(Propuesta p, Clase clase, Representada institucion, Campo campo, Atributo atributo,
            UUID dato, String anterior, String valor, AltaDto alta, CoberturaPropuestaDto cobertura) {
        return new PropuestaDto(p.id(), clase, p.estado(), p.creada(), institucion, campo, atributo, dato, anterior, valor,
                alta, cobertura, p.fuente().map(FuenteDto::de).orElse(null), p.pedido().orElse(null), p.respuesta().orElse(null),
                p.resolucion().flatMap(Resolucion::motivo).orElse(null), p.resolucion().map(Resolucion::cuando).orElse(null),
                p.version());
    }
}
