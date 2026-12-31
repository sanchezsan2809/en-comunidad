package ar.encomunidad.web;

import static java.util.stream.Collectors.toMap;

import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.propuestas.EnvioDePropuestas;
import ar.encomunidad.propuestas.Propuesta;
import ar.encomunidad.propuestas.Propuestas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Piden una cuenta (ver {@link Seguridad}). Nada de lo que se hace acá cambia el directorio. */
@RestController
@RequestMapping(path = "/api/v1/propuestas", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Propuestas")
class PropuestasController {

    private final EnvioDePropuestas envio;
    private final Propuestas propuestas;
    private final Directorio directorio;

    PropuestasController(EnvioDePropuestas envio, Propuestas propuestas, Directorio directorio) {
        this.envio = envio;
        this.propuestas = propuestas;
        this.directorio = directorio;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Proponer un alta, una corrección, un aviso o un cambio de función",
            description = "Queda pendiente. No se publica hasta que alguien la revise.")
    PropuestaDto enviar(@RequestBody PropuestaNuevaDto nueva, @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(envio.enviar(usuario.id(), Optional.ofNullable(nueva.institucion()), nueva.aContenido(),
                nueva.aFuente(envio.hoy())));
    }

    @GetMapping("/mias")
    @Operation(summary = "Las propias, de la más nueva a la más vieja")
    PropuestaDto.Lista mias(@Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        List<Propuesta> propias = propuestas.de(usuario.id());
        Map<String, Ficha> fichas = propias.stream().allMatch(p -> p.institucion().isEmpty()) ? Map.of()
                : directorio.fichas().stream().collect(toMap(f -> f.institucion().id(), Function.identity()));
        return new PropuestaDto.Lista(propias.stream()
                .map(p -> PropuestaDto.de(p, p.institucion().map(id -> fichas.get(id.toString())))).toList());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ver una propuesta", description = """
            Solo quien la envió y quienes revisan. Para los demás responde 404, igual que si no existiera.""")
    PropuestaDto ver(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(propuestas.porId(id)
                .filter(p -> p.autor().equals(usuario.id()) || usuario.puede(Rol.REVISION))
                .orElseThrow(EnvioDePropuestas::inexistente));
    }

    @PostMapping("/{id}/respuesta")
    @Operation(summary = "Completar los datos pedidos", description = """
            Solo quien la envió. Se manda la propuesta entera, corregida, y vuelve a quedar pendiente.""")
    PropuestaDto responder(@PathVariable UUID id, @RequestBody PropuestaNuevaDto corregida,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(envio.responder(id, usuario.id(), corregida.aContenido(), corregida.aFuente(envio.hoy()),
                Optional.ofNullable(corregida.respuesta())));
    }

    private PropuestaDto describir(Propuesta propuesta) {
        return PropuestaDto.de(propuesta, propuesta.institucion().flatMap(id -> directorio.porId(id.toString())));
    }
}
