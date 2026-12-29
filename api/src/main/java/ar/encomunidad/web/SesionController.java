package ar.encomunidad.web;

import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.web.SesionDto.CambioDeClaveDto;
import ar.encomunidad.web.SesionDto.IngresoDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sesion")
@Tag(name = "Sesión")
class SesionController {

    private final Cuentas cuentas;
    private final Directorio directorio;
    private final CsrfTokenRepository csrf;

    SesionController(Cuentas cuentas, Directorio directorio, CsrfTokenRepository csrf) {
        this.cuentas = cuentas;
        this.directorio = directorio;
        this.csrf = csrf;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Quién ingresó", description = """
            Sin sesión también responde 200, con el usuario en null. Deja en la cookie `XSRF-TOKEN` lo que hay que repetir en
            la cabecera `X-XSRF-TOKEN` de todo pedido que modifique algo.""")
    SesionDto sesion(@Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario,
            @Parameter(hidden = true) CsrfToken token) {
        // Recién al leerlo se genera y se manda, si el navegador no lo tenía.
        token.getToken();
        return usuario == null ? new SesionDto(null) : describir(usuario);
    }

    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Ingresar", description = """
            401 `ingreso-incorrecto` si el correo no existe, la clave no coincide o la cuenta está desactivada, sin decir cuál.""")
    SesionDto ingresar(@RequestBody IngresoDto ingreso, HttpServletRequest pedido, HttpServletResponse respuesta) {
        Usuario usuario = cuentas.ingresar(ingreso.correo(), ingreso.clave())
                .orElseThrow(ErrorDeConsulta::ingresoIncorrecto);
        UsuarioDeLaSesion.abrir(pedido, usuario);
        // El token de antes de ingresar tampoco sigue sirviendo.
        csrf.saveToken(csrf.generateToken(pedido), pedido, respuesta);
        return describir(usuario);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Cerrar la sesión")
    void salir(HttpServletRequest pedido) {
        UsuarioDeLaSesion.cerrar(pedido);
    }

    @PutMapping(path = "/clave", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Cambiar la propia clave", description = "Cierra las demás sesiones de la cuenta.")
    SesionDto cambiarClave(@RequestBody CambioDeClaveDto cambio,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario, HttpServletRequest pedido) {
        Usuario nuevo = cuentas.cambiarClave(usuario.id(), cambio.actual(), cambio.nueva(), pedido.getSession().getId());
        pedido.changeSessionId();
        return describir(nuevo);
    }

    private SesionDto describir(Usuario usuario) {
        return new SesionDto(UsuarioDto.de(usuario,
                id -> directorio.porId(id).map(f -> f.institucion().nombre()).orElseThrow()));
    }
}
