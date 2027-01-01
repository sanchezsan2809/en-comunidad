package ar.encomunidad.web;

import ar.encomunidad.acuerdos.AcuerdoRechazado;
import ar.encomunidad.cuentas.CuentaRechazada;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.propuestas.PropuestaRechazada;
import ar.encomunidad.recorridos.RecorridoRechazado;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Todos los errores salen como ProblemDetail (RFC 9457), en español y con un {@code codigo} estable. */
@RestControllerAdvice
class ManejoDeErrores extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ManejoDeErrores.class);

    @ExceptionHandler
    ProblemDetail errorDeConsulta(ErrorDeConsulta e) {
        return problema(e.estado(), e.codigo(), e.titulo(), e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail cuentaRechazada(CuentaRechazada e) {
        return errorDeConsulta(ErrorDeConsulta.de(e));
    }

    @ExceptionHandler
    ProblemDetail propuestaRechazada(PropuestaRechazada e) {
        return errorDeConsulta(ErrorDeConsulta.de(e));
    }

    @ExceptionHandler
    ProblemDetail acuerdoRechazado(AcuerdoRechazado e) {
        return errorDeConsulta(ErrorDeConsulta.de(e));
    }

    @ExceptionHandler
    ProblemDetail recorridoRechazado(RecorridoRechazado e) {
        return errorDeConsulta(ErrorDeConsulta.de(e));
    }

    @ExceptionHandler
    ProblemDetail sinSesion(AuthenticationException e) {
        return problema(HttpStatus.UNAUTHORIZED, "sin-sesion", "Sin sesión", "Para hacer esto hay que ingresar con una cuenta.");
    }

    @ExceptionHandler
    ProblemDetail sinPermiso(AccessDeniedException e, @AuthenticationPrincipal Usuario usuario) {
        if (e instanceof CsrfException) {
            return problema(HttpStatus.FORBIDDEN, "csrf-invalido", "Pedido sin protección",
                    "No pudimos comprobar que el pedido salió de esta página. Recargala y probá de nuevo.");
        }
        if (usuario != null && usuario.debeCambiarClave()) {
            return problema(HttpStatus.FORBIDDEN, "clave-temporal", "Clave temporal",
                    "Antes de seguir, cambiá la clave temporal por una propia.");
        }
        return problema(HttpStatus.FORBIDDEN, "sin-permiso", "Sin permiso", "Tu cuenta no tiene permiso para hacer esto.");
    }

    /** Spring Security no deja pasar direcciones mal formadas. */
    @ExceptionHandler
    ProblemDetail pedidoRechazado(RequestRejectedException e) {
        return pedidoInvalido(HttpStatus.BAD_REQUEST);
    }

    /** La base no responde. No es un error del pedido: vale la pena reintentar. */
    @ExceptionHandler({CannotCreateTransactionException.class, DataAccessResourceFailureException.class})
    ProblemDetail sinBase(Exception e) {
        LOG.error("La base de datos no responde", e);
        return problema(HttpStatus.SERVICE_UNAVAILABLE, "directorio-no-disponible", "Directorio no disponible",
                "El directorio no está disponible en este momento. Probá de nuevo más tarde.");
    }

    /** El registro omite el mensaje de la excepción, que puede citar un dato (ver ExcepcionSinMensaje). */
    @ExceptionHandler
    ProblemDetail errorInesperado(Exception e) {
        LOG.error("Error inesperado", e);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "error-interno", "Error interno",
                "No pudimos resolver la consulta. Probá de nuevo más tarde.");
    }

    /** Errores que detecta Spring antes de llegar a un controlador. Sus mensajes están en inglés y no se muestran. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object cuerpo, HttpHeaders cabeceras, HttpStatusCode estado, WebRequest pedido) {
        ProblemDetail problema = switch (estado.value()) {
            case 404 -> problema(estado, "ruta-inexistente", "Ruta inexistente", "Esta dirección no existe en la API.");
            case 405 -> problema(estado, "metodo-no-permitido", "Método no permitido", "Esta dirección no admite ese método.");
            default -> pedidoInvalido(estado);
        };
        return super.handleExceptionInternal(e, problema, cabeceras, estado, pedido);
    }

    private static ProblemDetail pedidoInvalido(HttpStatusCode estado) {
        return problema(estado, "pedido-invalido", "Pedido inválido", "No se pudo interpretar el pedido.");
    }

    private static ProblemDetail problema(HttpStatusCode estado, String codigo, String titulo, String detalle) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, detalle);
        problema.setTitle(titulo);
        problema.setProperty("codigo", codigo);
        return problema;
    }
}
