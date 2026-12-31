package ar.encomunidad.web;

import ar.encomunidad.auditoria.Cambio;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.propuestas.Contenido.Alta;
import ar.encomunidad.propuestas.Contenido.CambioDeCobertura;
import ar.encomunidad.propuestas.Contenido.CorreccionDeAtributo;
import ar.encomunidad.propuestas.Contenido.CorreccionDeDato;
import ar.encomunidad.propuestas.MotivoDeRechazo;
import ar.encomunidad.propuestas.Propuesta;
import ar.encomunidad.propuestas.RevisionDePropuestas.Decision;
import ar.encomunidad.web.FichaDto.CoberturaDto;
import ar.encomunidad.web.FichaDto.DatoDto;
import ar.encomunidad.web.FichaDto.FuenteDto;
import ar.encomunidad.web.UsuarioDto.Representada;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Lo que ven y mandan quienes revisan. */
final class RevisionDto {

    private RevisionDto() {
    }

    @Schema(name = "Bandeja")
    record BandejaDto(List<PorRevisarDto> propuestas) {
    }

    @Schema(name = "PropuestaPorRevisar")
    record PorRevisarDto(
            PropuestaDto propuesta,
            @Schema(description = "Correo de quien la envió") String autor,
            boolean propia,
            @Schema(description = "false si es propia y no representa a esa institución") boolean puedeAprobar,
            @Schema(description = "Al aprobarla hay que confirmar que el contacto es institucional") boolean tieneContactos,
            @Schema(description = "En DATO, el que se reemplaza o, si no reemplaza a ninguno, los vigentes del mismo campo. "
                    + "En AVISO, el que no funciona") List<DatoDto> actuales,
            @Schema(nullable = true, description = "En ATRIBUTO, lo que dice la ficha ahora") String valorActual,
            @Schema(description = "En COBERTURA, la que dice la ficha ahora. null si no cumple esa función",
                    types = {"object", "null"}) CoberturaDto coberturaActual,
            @Schema(description = "En ALTA, las que ya están y se llaman igual") List<Representada> mismoNombre) {

        /** @param fichas todas, para encontrar las del mismo nombre */
        static PorRevisarDto de(Propuesta p, Usuario quien, Map<UUID, String> correos, Map<String, Ficha> fichas) {
            Optional<Ficha> ficha = p.institucion().map(id -> fichas.get(id.toString()));
            PropuestaDto propuesta = PropuestaDto.de(p, ficha);
            List<DatoDto> actuales = ficha.stream().flatMap(f -> f.datos().stream())
                    .filter(d -> propuesta.dato() != null ? d.id().equals(propuesta.dato())
                            : d.campo() == propuesta.campo() && d.vigencia().estado() != Vigencia.Estado.DESCARTADO)
                    .map(DatoDto::de).toList();
            String actual = p.contenido() instanceof CorreccionDeAtributo c
                    ? ficha.flatMap(c.atributo()::de).orElse(null) : null;
            CoberturaDto cobertura = p.contenido() instanceof CambioDeCobertura c
                    ? ficha.flatMap(f -> f.cobertura(c.funcion())).filter(Cobertura::estaVigente).map(CoberturaDto::de).orElse(null)
                    : null;
            List<Representada> iguales = !(p.contenido() instanceof Alta alta) ? List.of() : fichas.values().stream()
                    .filter(f -> f.seLlama(alta.nombre()))
                    .map(f -> new Representada(f.institucion().id(), f.institucion().nombre())).toList();
            return new PorRevisarDto(propuesta, correos.get(p.autor()), p.autor().equals(quien.id()), p.laPuedeAprobar(quien),
                    tieneContactos(p), actuales, actual, cobertura, iguales);
        }


        private static boolean tieneContactos(Propuesta p) {
            return switch (p.contenido()) {
                case Alta a -> a.datos().keySet().stream().anyMatch(Campo::esDeContacto);
                case CorreccionDeDato c -> c.campo().esDeContacto();
                default -> false;
            };
        }
    }

    @Schema(name = AprobacionDto.NOMBRE, requiredProperties = "version")
    record AprobacionDto(
            Long version,
            @Schema(description = "CONFIRMADO solo si se comprobó con la institución. Obligatoria salvo en AVISO y al retirar una función",
                    allowableValues = {"CONFIRMADO", "POR_CONFIRMAR"}) Vigencia.Estado vigencia,
            @Schema(description = "Obligatorio si tiene contactos") Boolean contactoInstitucional) {

        static final String NOMBRE = "Aprobacion";

        Decision aDecision() {
            return new Decision(Optional.ofNullable(vigencia), Boolean.TRUE.equals(contactoInstitucional));
        }
    }

    @Schema(name = "Rechazo")
    record RechazoDto(Long version, MotivoDeRechazo motivo) {
    }

    @Schema(name = "PedidoDeDatos")
    record PedidoDto(Long version, String pedido) {
    }

    @Schema(name = "Historial")
    record HistorialDto(
            @Schema(description = "true si la ficha viene de la carga inicial, que no tiene autor") boolean cargaInicial,
            List<CambioDto> cambios) {

        static HistorialDto de(List<Cambio> cambios, Map<UUID, String> correos) {
            return new HistorialDto(cambios.stream().noneMatch(c -> c.que().equals(Cambio.ALTA)),
                    cambios.stream().map(c -> CambioDto.de(c, correos)).toList());
        }
    }

    @Schema(name = "Cambio")
    record CambioDto(
            UUID id,
            Instant fecha,
            @Schema(description = "ALTA, COBERTURA, un campo o un atributo") String que,
            @Schema(nullable = true) String valorAnterior,
            @Schema(nullable = true, description = "null si solo se descartó") String valorNuevo,
            Vigencia.Estado vigencia,
            FuenteDto fuente,
            String autor,
            @Schema(description = "Puede ser la misma persona, si representa a la institución") String revisor,
            Rol rolDelRevisor) {

        static CambioDto de(Cambio c, Map<UUID, String> correos) {
            return new CambioDto(c.id(), c.fecha(), c.que(), c.valorAnterior().orElse(null), c.valorNuevo().orElse(null),
                    c.vigencia(), FuenteDto.de(c.fuente()), correos.get(c.autor()), correos.get(c.revisor()), c.rolDelRevisor());
        }
    }
}
