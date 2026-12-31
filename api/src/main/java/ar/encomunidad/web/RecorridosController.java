package ar.encomunidad.web;

import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.recorridos.ConsultaDeRecorrido;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.web.RecorridoDto.SituacionDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lo que se consulta no se guarda, no se registra y no se repite en los errores (ADR 12). */
@RestController
@RequestMapping(path = "/api/v1/recorridos", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Recorridos")
class RecorridosController {

    private final ConsultaDeRecorrido consulta;
    private final Directorio directorio;

    RecorridosController(ConsultaDeRecorrido consulta, Directorio directorio) {
        this.consulta = consulta;
        this.directorio = directorio;
    }

    @GetMapping("/situaciones")
    @Operation(summary = "Situaciones que tienen un recorrido",
            description = "Las publicadas. Quienes revisan ven también el último borrador de cada una.")
    ResponseEntity<RecorridoDto.Lista> situaciones(@Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return sinGuardar(new RecorridoDto.Lista(consulta.disponibles(veBorradores(usuario)).stream()
                .map(SituacionDto::de).sorted(OrdenAlfabetico.por(SituacionDto::nombre)).toList()));
    }

    @PostMapping("/consulta")
    @Operation(summary = "Qué hacer ante una situación desde una escuela", description = """
            Es un POST para que lo consultado no quede en la dirección. No modifica ni guarda nada, y como todo POST \
            pide el token de CSRF.""")
    @ApiResponse(responseCode = "200", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", description = "recorrido-inexistente, también para un borrador que no se puede ver, "
            + "o institucion-inexistente",
            content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                    schema = @Schema(implementation = ProblemDetail.class)))
    ResponseEntity<RecorridoDto> consultar(@RequestBody ConsultaDeRecorridoDto pedido,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        pedido.exigirCompleta();
        Institucion escuela = directorio.porId(pedido.escuela()).map(Ficha::institucion)
                .orElseThrow(ErrorDeConsulta::escuelaInexistente);
        return sinGuardar(consulta.para(pedido.situacion(), pedido.versionPedida(), escuela, pedido.aContexto(), veBorradores(usuario))
                .map(RecorridoDto::de).orElseThrow(ErrorDeConsulta::recorridoInexistente));
    }

    /** Sin cuenta, {@code usuario} es null. */
    private static boolean veBorradores(Usuario usuario) {
        return usuario != null && usuario.puede(Rol.REVISION);
    }

    private static <T> ResponseEntity<T> sinGuardar(T cuerpo) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(cuerpo);
    }
}
