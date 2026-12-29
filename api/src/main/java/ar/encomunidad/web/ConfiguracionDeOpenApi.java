package ar.encomunidad.web;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.models.media.JsonSchema;
import io.swagger.v3.oas.models.media.Schema;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(info = @Info(
        title = "En Comunidad",
        version = "v1",
        description = """
                Directorio territorial de instituciones de Pilar. API de solo lectura.

                - No hay paginación: el directorio tiene unos cientos de fichas y se devuelve completo.
                - Los campos sin dato van como `null`, no se omiten.
                - Los contactos solo están en la ficha de cada institución, y son los institucionales.
                - El `id` es una cadena opaca. No cambia al volver a cargar el directorio.
                - Los errores son `application/problem+json` (RFC 9457), con un `codigo` estable."""))
class ConfiguracionDeOpenApi {

    /** ProblemDetail no es un DTO propio: sus campos sí pueden faltar. */
    private static final String AJENO = "ProblemDetail";

    /**
     * Hace que el contrato diga lo mismo que las respuestas, porque la web genera sus tipos a partir de él:
     * los campos siempre están, y los que no tienen dato valen {@code null}.
     */
    @Bean
    OpenApiCustomizer camposObligatoriosYAnulables() {
        return api -> api.getComponents().getSchemas().forEach((nombre, esquema) -> {
            Map<String, Schema> campos = esquema.getProperties();
            if (nombre.equals(AJENO) || campos == null) {
                return;
            }
            campos.replaceAll((campo, tipo) -> anulable(tipo));
            esquema.setRequired(List.copyOf(campos.keySet()));
        });
    }

    /** springdoc describe mal dos casos: una referencia que puede ser null y un enum que puede ser null. */
    @SuppressWarnings("unchecked")
    private static Schema<?> anulable(Schema<?> tipo) {
        if (tipo.getTypes() == null || !tipo.getTypes().contains("null")) {
            return tipo;
        }
        if (tipo.get$ref() != null) {
            return new JsonSchema()
                    .description(tipo.getDescription())
                    .oneOf(List.of(new JsonSchema().$ref(tipo.get$ref()), new JsonSchema().types(Set.of("null"))));
        }
        if (tipo.getEnum() != null && !tipo.getEnum().contains(null)) {
            ((Schema<Object>) tipo).addEnumItemObject(null);
        }
        return tipo;
    }
}
