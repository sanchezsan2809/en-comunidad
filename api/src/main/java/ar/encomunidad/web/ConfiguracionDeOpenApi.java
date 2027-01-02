package ar.encomunidad.web;

import ar.encomunidad.web.AcuerdoDto.AcuerdoNuevoDto;
import ar.encomunidad.web.AcuerdoDto.ContactoNuevoDto;
import ar.encomunidad.web.AcuerdoDto.DecisionDto;
import ar.encomunidad.web.AcuerdoDto.VersionNuevaDto;
import ar.encomunidad.web.ConsultaDeRecorridoDto.ContextoDto;
import ar.encomunidad.web.CuentasDto.CambioDeCuentaDto;
import ar.encomunidad.web.PropuestaNuevaDto.FuentePropuestaDto;
import ar.encomunidad.web.RevisionDto.AprobacionDto;
import ar.encomunidad.web.VersionDeRecorridoDto.BorradorDto;
import ar.encomunidad.web.VersionDeRecorridoDto.FuenteNuevaDto;
import ar.encomunidad.web.VersionDeRecorridoDto.PasoNuevoDto;
import ar.encomunidad.web.VersionDeRecorridoDto.PublicacionDto;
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
                Directorio territorial de instituciones de Pilar. Consultarlo no pide cuenta.

                - No hay paginación: el directorio tiene unos cientos de fichas y se devuelve completo.
                - Los campos sin dato van como `null`, no se omiten.
                - Los contactos solo están en la ficha de cada institución, y son los institucionales.
                - El `id` es una cadena opaca. No cambia al volver a cargar el directorio.
                - Los errores son `application/problem+json` (RFC 9457), con un `codigo` estable."""))
class ConfiguracionDeOpenApi {

    /** Sus campos sí pueden faltar: ProblemDetail no es un DTO propio, y en los otros se manda solo lo que corresponde. */
    private static final Set<String> INCOMPLETOS = Set.of("ProblemDetail", CambioDeCuentaDto.NOMBRE,
            PropuestaNuevaDto.NOMBRE, FuentePropuestaDto.NOMBRE, AprobacionDto.NOMBRE,
            ConsultaDeRecorridoDto.NOMBRE, ContextoDto.NOMBRE,
            AcuerdoNuevoDto.NOMBRE, VersionNuevaDto.NOMBRE, DecisionDto.NOMBRE, ContactoNuevoDto.NOMBRE,
            BorradorDto.NOMBRE, FuenteNuevaDto.NOMBRE, PasoNuevoDto.NOMBRE, PublicacionDto.NOMBRE);

    /**
     * Hace que el contrato diga lo mismo que las respuestas, porque la web genera sus tipos a partir de él:
     * los campos siempre están, y los que no tienen dato valen {@code null}.
     */
    @Bean
    OpenApiCustomizer camposObligatoriosYAnulables() {
        return api -> api.getComponents().getSchemas().forEach((nombre, esquema) -> {
            Map<String, Schema> campos = esquema.getProperties();
            if (INCOMPLETOS.contains(nombre) || campos == null) {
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
