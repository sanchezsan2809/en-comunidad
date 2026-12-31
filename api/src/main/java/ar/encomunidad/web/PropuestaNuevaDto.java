package ar.encomunidad.web;

import static java.util.stream.Collectors.toMap;

import ar.encomunidad.directorio.Atributo;
import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.propuestas.Contenido.Alta;
import ar.encomunidad.propuestas.Contenido.AvisoDeDato;
import ar.encomunidad.propuestas.Contenido.CorreccionDeAtributo;
import ar.encomunidad.propuestas.Contenido.CorreccionDeDato;
import ar.encomunidad.propuestas.Contenido;
import ar.encomunidad.propuestas.Respaldo;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.TipoInstitucion;
import ar.encomunidad.web.PropuestaDto.AltaDto;
import ar.encomunidad.web.PropuestaDto.Clase;
import ar.encomunidad.web.PropuestaDto.CoberturaPropuestaDto;
import ar.encomunidad.web.PropuestaDto.DatoPropuestoDto;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Lo que manda quien propone o responde. El autor no viene acá: sale de la sesión. */
@Schema(name = PropuestaNuevaDto.NOMBRE, description = "Se completa lo que corresponde a la clase", requiredProperties = "clase")
record PropuestaNuevaDto(
        Clase clase,
        @Schema(description = "Obligatoria salvo en ALTA. Al responder no se puede cambiar") UUID institucion,
        @Schema(description = "En DATO") Campo campo,
        @Schema(description = "En ATRIBUTO") Atributo atributo,
        @Schema(description = "En AVISO, el que no funciona. En DATO, el que se reemplaza, si reemplaza a uno") UUID dato,
        @Schema(description = "En DATO y ATRIBUTO") String valor,
        @Schema(description = "En ALTA") AltaDto alta,
        @Schema(description = "En COBERTURA. Al responder no se puede cambiar la función ni si la retira")
        CoberturaPropuestaDto cobertura,
        @Schema(description = "Obligatoria salvo en AVISO") FuentePropuestaDto fuente,
        @Schema(description = "Solo al responder") String respuesta) {

    static final String NOMBRE = "PropuestaNueva";

    enum ClaseDeFuente { DOCUMENTO, CONFIRMACION }

    @Schema(name = FuentePropuestaDto.NOMBRE, requiredProperties = "clase")
    record FuentePropuestaDto(
            ClaseDeFuente clase,
            @Schema(description = "En DOCUMENTO") String nombre,
            @Schema(description = "Opcional, en DOCUMENTO") String enlace,
            @Schema(description = "AAAA o AAAA-MM-DD. Obligatoria, y con el día, en CONFIRMACION") String fecha) {

        static final String NOMBRE = "FuentePropuesta";

        Fuente aFuente(LocalDate hoy) {
            if (clase == null) {
                throw ErrorDeConsulta.datoInvalido("Falta elegir la clase de fuente.");
            }
            return switch (clase) {
                case DOCUMENTO -> Respaldo.documento(nombre, Optional.ofNullable(enlace), Optional.ofNullable(fecha), hoy);
                case CONFIRMACION -> Respaldo.confirmacion(Optional.ofNullable(fecha), hoy);
            };
        }
    }

    Contenido aContenido() {
        if (clase == null) {
            throw ErrorDeConsulta.datoInvalido("Falta elegir qué se propone.");
        }
        return switch (clase) {
            case ALTA -> aAlta();
            case DATO -> new CorreccionDeDato(campo, valor, Optional.ofNullable(dato));
            case ATRIBUTO -> new CorreccionDeAtributo(atributo, valor);
            case AVISO -> new AvisoDeDato(dato);
            case COBERTURA -> {
                if (cobertura == null) {
                    throw ErrorDeConsulta.datoInvalido("Falta elegir la función.");
                }
                yield cobertura.aContenido();
            }
            case BORRADA -> throw ErrorDeConsulta.datoInvalido("Falta elegir qué se propone.");
        };
    }

    Optional<Fuente> aFuente(LocalDate hoy) {
        return clase == Clase.AVISO ? Optional.empty() : Optional.ofNullable(fuente).map(f -> f.aFuente(hoy));
    }

    private Alta aAlta() {
        if (alta == null || vacio(alta.localidad()) || vacio(alta.tipo())) {
            throw ErrorDeConsulta.datoInvalido("Faltan el nombre, la localidad o el tipo.");
        }
        List<DatoPropuestoDto> datos = alta.datos() == null ? List.of() : alta.datos();
        if (datos.stream().anyMatch(d -> d == null || d.campo() == null || d.valor() == null)
                || datos.stream().map(DatoPropuestoDto::campo).distinct().count() < datos.size()) {
            throw ErrorDeConsulta.datoInvalido("Cada dato va una sola vez, con su valor.");
        }
        return new Alta(alta.nombre(), new Localidad(alta.localidad()), new TipoInstitucion(alta.tipo()),
                Optional.ofNullable(alta.direccion()), datos.stream().collect(toMap(DatoPropuestoDto::campo, DatoPropuestoDto::valor)),
                Optional.ofNullable(alta.cobertura()).map(CoberturaPropuestaDto::aContenido));
    }

    private static boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }
}
