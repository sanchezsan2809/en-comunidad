package ar.encomunidad.web;

import static java.util.stream.Collectors.toMap;

import ar.encomunidad.acuerdos.Acuerdo;
import ar.encomunidad.acuerdos.Contacto;
import ar.encomunidad.acuerdos.GestionDeAcuerdos.Registro;
import ar.encomunidad.acuerdos.GestionDeAcuerdos;
import ar.encomunidad.acuerdos.Parte;
import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.web.AcuerdoDto.AcuerdoNuevoDto;
import ar.encomunidad.web.AcuerdoDto.CambioDto;
import ar.encomunidad.web.AcuerdoDto.ConstanciaDto;
import ar.encomunidad.web.AcuerdoDto.ContactoNuevoDto;
import ar.encomunidad.web.AcuerdoDto.DecisionDto;
import ar.encomunidad.web.AcuerdoDto.HistorialDto;
import ar.encomunidad.web.AcuerdoDto.VersionNuevaDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Todas piden una cuenta (ver {@link Seguridad}). Lo que puede cada una lo decide {@link GestionDeAcuerdos}. */
@RestController
@RequestMapping(path = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Acuerdos")
class AcuerdosController {

    private final GestionDeAcuerdos gestion;
    private final Directorio directorio;
    private final Cuentas cuentas;

    AcuerdosController(GestionDeAcuerdos gestion, Directorio directorio, Cuentas cuentas) {
        this.gestion = gestion;
        this.directorio = directorio;
        this.cuentas = cuentas;
    }

    @GetMapping("/instituciones/{id}/acuerdos")
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ErrorDeInstitucion
    @Operation(summary = "Acuerdos de una institución", description = """
            Los mismos desde cualquiera de las dos. Lo que nunca aceptaron ambas lo ven solo ellas y quienes revisan.""")
    AcuerdoDto.Lista de(@PathVariable String id, @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        Ficha ficha = directorio.porId(id).orElseThrow(() -> ErrorDeConsulta.institucionInexistente(id));
        UUID institucion = UUID.fromString(ficha.institucion().id());
        return new AcuerdoDto.Lista(gestion.de(institucion, usuario).stream().map(a -> describir(a, usuario)).toList(),
                usuario.puede(Rol.REVISION) || usuario.representaA(institucion));
    }

    @PostMapping("/acuerdos")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cargar un acuerdo", description = """
            Queda pendiente hasta que acepten las dos instituciones. Si lo carga una cuenta de una de ellas, esa ya aceptó.""")
    AcuerdoDto cargar(@RequestBody AcuerdoNuevoDto nuevo, @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        List<Parte> partes = nuevo.aPartes();
        return describir(gestion.cargar(usuario, partes.get(0), partes.get(1), nuevo.proposito(),
                Optional.ofNullable(nuevo.vencimiento()), Boolean.TRUE.equals(nuevo.contactoInstitucional())), usuario);
    }

    @PostMapping("/acuerdos/{id}/versiones")
    @Operation(summary = "Proponer un cambio o una renovación", description = """
            Crea otra versión. La vigente no cambia hasta que acepten las dos instituciones.""")
    AcuerdoDto proponer(@PathVariable UUID id, @RequestBody VersionNuevaDto nueva,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(gestion.proponer(id, usuario, nueva.proposito(), Optional.ofNullable(nueva.vencimiento())), usuario);
    }

    @PostMapping("/acuerdos/{id}/versiones/{version}/conformidad")
    @Operation(summary = "Aceptar una versión en nombre de una de las partes", description = """
            Con una cuenta que la representa, o con una constancia que registra quien revisa. Si ya había una constancia, la \
            cuenta la ratifica.""")
    AcuerdoDto aceptar(@PathVariable UUID id, @PathVariable int version, @RequestBody DecisionDto decision,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(gestion.aceptar(id, version, usuario, decision.aDecision()), usuario);
    }

    @PostMapping("/acuerdos/{id}/versiones/{version}/rechazo")
    @Operation(summary = "Rechazar una versión pendiente")
    AcuerdoDto rechazar(@PathVariable UUID id, @PathVariable int version, @RequestBody DecisionDto decision,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(gestion.rechazar(id, version, usuario, decision.aDecision()), usuario);
    }

    @PutMapping("/acuerdos/{id}/partes/{institucion}")
    @Operation(summary = "Cambiar el contacto de una de las partes", description = "No pide la conformidad de la otra.")
    AcuerdoDto cambiarContacto(@PathVariable UUID id, @PathVariable UUID institucion, @RequestBody ContactoNuevoDto nuevo,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(gestion.cambiarContacto(id, usuario, AcuerdoDto.decision(institucion, nuevo.constancia()),
                new Contacto(nuevo.cargo(), nuevo.via()),
                Boolean.TRUE.equals(nuevo.contactoInstitucional())), usuario);
    }

    @PostMapping("/acuerdos/{id}/baja")
    @Operation(summary = "Dar de baja el acuerdo", description = "Alcanza con una de las partes. Es final.")
    AcuerdoDto darDeBaja(@PathVariable UUID id, @RequestBody DecisionDto decision,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(gestion.darDeBaja(id, usuario, decision.aDecision()), usuario);
    }

    @PostMapping("/acuerdos/{id}/borrado")
    @Operation(summary = "Borrar los textos por tener datos de una persona", description = """
            También es una baja. Quedan las instituciones, las fechas y quién hizo cada cosa.""")
    AcuerdoDto borrarTextos(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(gestion.borrarTextos(id, usuario), usuario);
    }

    @GetMapping("/acuerdos/{id}/historial")
    @Operation(summary = "Qué pasó con un acuerdo, de lo más nuevo a lo más viejo", description = """
            Solo para las dos instituciones y quienes revisan. No repite lo que decían los textos.""")
    HistorialDto historial(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        Registro registro = gestion.historial(id, usuario);
        Map<UUID, String> correos = !usuario.puede(Rol.REVISION) ? Map.of()
                : cuentas.todas().stream().collect(toMap(Usuario::id, Usuario::correo));
        return new HistorialDto(registro.cambios().stream().map(c -> new CambioDto(c.id(), c.fecha(), c.que(), c.version().orElse(null),
                c.institucion().orElse(null), c.constancia().flatMap(registro.acuerdo()::constancia).map(ConstanciaDto::de).orElse(null),
                correos.get(c.usuario()))).toList());
    }

    private AcuerdoDto describir(Acuerdo acuerdo, Usuario usuario) {
        return AcuerdoDto.de(acuerdo, gestion, usuario,
                id -> directorio.porId(id.toString()).map(f -> f.institucion().nombre()).orElseThrow());
    }
}
