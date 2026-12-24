package ar.encomunidad.directorio.archivo;

import ar.encomunidad.directorio.Perimetro;
import ar.encomunidad.directorio.archivo.ArchivoJson.GeometriaJson;
import ar.encomunidad.red.Coordenada;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;

/** Lee una geometría GeoJSON de tipo Polygon o MultiPolygon. En GeoJSON la longitud va antes que la latitud. */
final class LectorDeGeometria {

    private LectorDeGeometria() {
    }

    /** @throws IllegalArgumentException si la geometría está mal formada */
    static Perimetro leer(GeometriaJson geometria) {
        if (geometria == null || geometria.type() == null || geometria.coordinates() == null) {
            throw new IllegalArgumentException("falta el tipo o las coordenadas");
        }
        return new Perimetro(switch (geometria.type()) {
            case "Polygon" -> List.of(poligono(geometria.coordinates()));
            case "MultiPolygon" -> lista(geometria.coordinates(), LectorDeGeometria::poligono);
            default -> throw new IllegalArgumentException("tipo de geometría desconocido \"" + geometria.type() + "\"");
        });
    }

    private static List<List<Coordenada>> poligono(JsonNode nodo) {
        return lista(nodo, anillo -> lista(anillo, LectorDeGeometria::punto));
    }

    private static Coordenada punto(JsonNode nodo) {
        if (!nodo.isArray() || nodo.size() != 2 || !nodo.get(0).isNumber() || !nodo.get(1).isNumber()) {
            throw new IllegalArgumentException("un punto no tiene la forma [longitud, latitud]");
        }
        return new Coordenada(nodo.get(1).asDouble(), nodo.get(0).asDouble());
    }

    private static <T> List<T> lista(JsonNode nodo, Function<JsonNode, T> leer) {
        if (!nodo.isArray()) {
            throw new IllegalArgumentException("las coordenadas no tienen la forma de un polígono");
        }
        List<T> valores = new ArrayList<>();
        nodo.forEach(n -> valores.add(leer.apply(n)));
        return valores;
    }
}
