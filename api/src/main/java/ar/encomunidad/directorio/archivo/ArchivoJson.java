package ar.encomunidad.directorio.archivo;

import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * Forma del archivo que genera herramientas/exportar-directorio.cjs, antes de validar.
 *
 * @param perimetros geometría GeoJSON de cada localidad. Opcional: los archivos anteriores no lo tienen
 */
record ArchivoJson(
        List<String> localidades,
        Map<String, GeometriaJson> perimetros,
        List<RecurseroJson> recurseros,
        List<InstitucionJson> instituciones) {

    record GeometriaJson(String type, JsonNode coordinates) {
    }

    record RecurseroJson(String clave, String nombre, Integer anio) {
    }

    record InstitucionJson(
            String id,
            String nombre,
            List<String> alias,
            String localidad,
            String tipo,
            String direccion,
            Double latitud,
            Double longitud,
            String precision,
            String gestion,
            String servicioEsencial,
            List<String> necesidades,
            Map<String, List<String>> recurseros,
            String revisada,
            List<FuenteJson> fuentes,
            List<DatoJson> datos) {
    }

    record FuenteJson(String nombre, String enlace, String fecha) {
    }

    record VigenciaJson(String estado, String desde) {
    }

    record DatoJson(String campo, String valor, FuenteJson fuente, VigenciaJson vigencia, String aclaracion) {
    }
}
