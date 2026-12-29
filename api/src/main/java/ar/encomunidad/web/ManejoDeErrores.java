package ar.encomunidad.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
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
            case 405 -> problema(estado, "metodo-no-permitido", "Método no permitido", "La API es de solo lectura: usá GET.");
            default -> problema(estado, "pedido-invalido", "Pedido inválido", "No se pudo interpretar el pedido.");
        };
        return super.handleExceptionInternal(e, problema, cabeceras, estado, pedido);
    }

    private static ProblemDetail problema(HttpStatusCode estado, String codigo, String titulo, String detalle) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, detalle);
        problema.setTitle(titulo);
        problema.setProperty("codigo", codigo);
        return problema;
    }
}
