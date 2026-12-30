package ar.encomunidad.web;

import static java.util.stream.Collectors.toMap;

import ar.encomunidad.auditoria.Historial;
import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.propuestas.EstadoDePropuesta;
import ar.encomunidad.propuestas.Propuesta;
import ar.encomunidad.propuestas.Propuestas;
import ar.encomunidad.propuestas.RevisionDePropuestas;
import ar.encomunidad.web.RevisionDto.AprobacionDto;
import ar.encomunidad.web.RevisionDto.BandejaDto;
import ar.encomunidad.web.RevisionDto.HistorialDto;
import ar.encomunidad.web.RevisionDto.PedidoDto;
import ar.encomunidad.web.RevisionDto.PorRevisarDto;
import ar.encomunidad.web.RevisionDto.RechazoDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Solo para revisión y administración (ver {@link Seguridad}). */
@RestController
@RequestMapping(path = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Revisión")
class RevisionController {

    private final RevisionDePropuestas revision;
    private final Propuestas propuestas;
    private final Historial historial;
    private final Directorio directorio;
    private final Cuentas cuentas;

    RevisionController(RevisionDePropuestas revision, Propuestas propuestas, Historial historial, Directorio directorio,
            Cuentas cuentas) {
        this.revision = revision;
        this.propuestas = propuestas;
        this.historial = historial;
        this.directorio = directorio;
        this.cuentas = cuentas;
    }

    @GetMapping("/propuestas")
    @Operation(summary = "Propuestas en un estado, de la más vieja a la más nueva")
    BandejaDto bandeja(@RequestParam(defaultValue = "PENDIENTE") EstadoDePropuesta estado,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        Map<String, Ficha> fichas =
                directorio.fichas().stream().collect(toMap(f -> f.institucion().id(), Function.identity()));
        Map<UUID, String> correos = correos();
        return new BandejaDto(propuestas.en(estado).stream()
                .map(p -> PorRevisarDto.de(p, usuario, correos, fichas)).toList());
    }

    @PostMapping("/propuestas/{id}/aprobacion")
    @Operation(summary = "Aprobar y publicar", description = """
            Cambia el directorio y registra el cambio, o no hace nada. 409 si la propuesta o el dato cambiaron.""")
    PropuestaDto aprobar(@PathVariable UUID id, @RequestBody AprobacionDto aprobacion,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(revision.aprobar(id, version(aprobacion.version()), usuario, aprobacion.aDecision()));
    }

    @PostMapping("/propuestas/{id}/rechazo")
    @Operation(summary = "Rechazar", description = "Con DATOS_DE_UNA_PERSONA se borra lo propuesto.")
    PropuestaDto rechazar(@PathVariable UUID id, @RequestBody RechazoDto rechazo,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        if (rechazo.motivo() == null) {
            throw ErrorDeConsulta.datoInvalido("Falta elegir el motivo.");
        }
        return describir(revision.rechazar(id, version(rechazo.version()), usuario, rechazo.motivo()));
    }

    @PostMapping("/propuestas/{id}/pedido-de-datos")
    @Operation(summary = "Pedir a quien la envió que la complete")
    PropuestaDto pedirDatos(@PathVariable UUID id, @RequestBody PedidoDto pedido) {
        return describir(revision.pedirDatos(id, version(pedido.version()), pedido.pedido()));
    }

    @GetMapping("/instituciones/{id}/historial")
    @Operation(summary = "Cambios de una ficha, del más nuevo al más viejo")
    HistorialDto historial(@PathVariable String id) {
        Ficha ficha = directorio.porId(id).orElseThrow(() -> ErrorDeConsulta.institucionInexistente(id));
        return HistorialDto.de(historial.de(UUID.fromString(ficha.institucion().id())), correos());
    }

    private static long version(Long version) {
        if (version == null) {
            throw ErrorDeConsulta.datoInvalido("Falta la versión de la propuesta.");
        }
        return version;
    }

    private Map<UUID, String> correos() {
        return cuentas.todas().stream().collect(toMap(Usuario::id, Usuario::correo));
    }

    private PropuestaDto describir(Propuesta propuesta) {
        return PropuestaDto.de(propuesta, propuesta.institucion().flatMap(id -> directorio.porId(id.toString())));
    }
}
