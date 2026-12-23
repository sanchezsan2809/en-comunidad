package ar.encomunidad.directorio.archivo;

import java.util.List;
import java.util.Map;

/** Forma del archivo que genera herramientas/exportar-directorio.cjs, antes de validar. */
record ArchivoJson(List<String> localidades, List<RecurseroJson> recurseros, List<InstitucionJson> instituciones) {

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
            Map<String, List<String>> recurseros) {
    }
}
