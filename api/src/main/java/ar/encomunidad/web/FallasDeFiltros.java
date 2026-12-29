package ar.encomunidad.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * La sesión y los permisos se resuelven antes de llegar a un controlador. Si algo falla ahí, por ejemplo porque la base
 * no responde, el error también sale por {@link ManejoDeErrores}. Si no, Tomcat registraría su mensaje.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class FallasDeFiltros extends OncePerRequestFilter {

    private final HandlerExceptionResolver errores;

    FallasDeFiltros(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver errores) {
        this.errores = errores;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        try {
            cadena.doFilter(pedido, respuesta);
        } catch (RuntimeException e) {
            if (respuesta.isCommitted() || errores.resolveException(pedido, respuesta, null, e) == null) {
                throw e;
            }
        }
    }
}
