package ar.encomunidad.directorio.postgres;

import ar.encomunidad.directorio.Perimetro;
import ar.encomunidad.red.Coordenada;
import java.util.List;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Coordenadas de un MultiPolygon de GeoJSON, con la longitud antes que la latitud. */
final class PerimetroJson {

    private static final JsonMapper JSON = JsonMapper.shared();

    private PerimetroJson() {
    }

    static String escribir(Perimetro perimetro) {
        return JSON.writeValueAsString(perimetro.poligonos().stream()
                .map(anillos -> anillos.stream()
                        .map(anillo -> anillo.stream().map(c -> List.of(c.longitud(), c.latitud())).toList())
                        .toList())
                .toList());
    }

    static Perimetro leer(String texto) {
        List<List<List<List<Double>>>> poligonos = JSON.readValue(texto, new TypeReference<>() { });
        return new Perimetro(poligonos.stream()
                .map(anillos -> anillos.stream()
                        .map(anillo -> anillo.stream().map(p -> new Coordenada(p.getLast(), p.getFirst())).toList())
                        .toList())
                .toList());
    }
}
