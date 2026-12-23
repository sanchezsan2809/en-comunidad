package ar.encomunidad.web;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(info = @Info(
        title = "En Comunidad",
        version = "v1",
        description = """
                Directorio territorial de instituciones de Pilar. API de solo lectura.

                - No hay paginación: el directorio tiene unos cientos de fichas y se devuelve completo.
                - Los campos sin dato van como `null`, no se omiten.
                - No se publican contactos.
                - El `id` es una cadena opaca y puede cambiar de formato.
                - Los errores son `application/problem+json` (RFC 9457), con un `codigo` estable."""))
class ConfiguracionDeOpenApi {
}
