package ar.encomunidad.red;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Compara el dominio con las respuestas del código del MVP (ver herramientas/exportar-paridad.cjs).
 * Usa datos ficticios. Con -Dparidad.dir=RUTA se compara contra el directorio real, que no se versiona.
 */
class ParidadConMvpTest {

    private static final Path DIR = Path.of(System.getProperty("paridad.dir", "src/test/resources/paridad"));

    @Test
    @DisplayName("Mismas instituciones, distancias y sedes principales que el MVP en todos los casos")
    void mismosResultados() throws IOException {
        Map<String, Institucion> directorio = new LinkedHashMap<>();
        filas("instituciones.tsv").map(ParidadConMvpTest::leer).forEach(i -> directorio.put(i.id(), i));
        ConsultaDeRed consulta = new ConsultaDeRed(directorio.values());
        List<String[]> casos = filas("casos.tsv").toList();
        assertTrue(!casos.isEmpty(), "No hay casos para comparar");
        for (String[] c : casos) {
            comparar(consulta, directorio, c);
        }
    }

    private static void comparar(ConsultaDeRed consulta, Map<String, Institucion> directorio, String[] c) {
        Optional<Institucion> origen = opcional(c[0]).map(directorio::get);
        Optional<String> recursero = opcional(c[3]);
        Alcance alcance = c[1].equals("5")
                ? RadioEnKm.alrededorDe(origen.orElseThrow(), 5)
                : new MismaLocalidad(new Localidad(c[2]), recursero);
        Predicate<Institucion> filtro = recursero.map(Filtros::porRecursero).orElse(Filtros.ninguno())
                .and(opcional(c[4]).map(Necesidad::desdeEtiqueta).map(Filtros::porNecesidad)
                        .orElse(Filtros.ninguno()));
        RedCercana red = origen.map(o -> consulta.desde(o, alcance, filtro))
                .orElseGet(() -> consulta.explorar(alcance, filtro));

        String caso = String.join(" | ", Arrays.copyOf(c, 5));
        assertEquals(esperado(c[5]), obtenido(red.efectores().stream()), "Efectores: " + caso);
        assertEquals(esperado(c[6]), obtenido(Stream.concat(red.principales().stream(), red.otrasSedes().stream())),
                "Red esencial: " + caso);
        // Sin origen no hay distancia: el MVP y el dominio solo coinciden en que haya una sede por servicio.
        if (origen.flatMap(Institucion::punto).isPresent()) {
            assertEquals(esperado(c[7]), obtenido(red.principales().stream()), "Principales: " + caso);
        }
    }

    private static Map<String, String> esperado(String columna) {
        return opcional(columna).stream().flatMap(t -> Arrays.stream(t.split(";")))
                .map(t -> t.split("=", -1))
                .collect(Collectors.toMap(p -> p[0], p -> p[1], (a, b) -> a, TreeMap::new));
    }

    private static Map<String, String> obtenido(Stream<Efector> efectores) {
        return efectores.collect(Collectors.toMap(e -> e.institucion().id(),
                e -> e.distanciaKm().isPresent() ? String.valueOf(Math.round(e.distanciaKm().getAsDouble() * 1000)) : "",
                (a, b) -> a, TreeMap::new));
    }

    private static Institucion leer(String[] f) {
        Optional<Coordenada> punto = opcional(f[4])
                .map(lat -> new Coordenada(Double.parseDouble(lat), Double.parseDouble(f[5])));
        // Los TSV guardan textos: se convierten a los tipos del dominio al leer.
        Map<String, Set<Localidad>> recurseros = opcional(f[8]).stream().flatMap(t -> Arrays.stream(t.split(";")))
                .map(t -> t.split("=", -1))
                .collect(Collectors.toMap(p -> p[0], p -> conjunto(p[1], ",", Localidad::new)));
        return new Institucion(f[0], f[1], new Localidad(f[2]), new TipoInstitucion(f[3]), punto,
                opcional(f[6]).map(s -> new Funcion(s, s, true)).stream().collect(Collectors.toSet()), conjunto(f[7], ";", Necesidad::desdeEtiqueta), recurseros);
    }

    private static <T> Set<T> conjunto(String texto, String separador, Function<String, T> convertir) {
        List<T> valores = opcional(texto).stream().flatMap(t -> Arrays.stream(t.split(separador)))
                .map(convertir).toList();
        Set<T> sinRepetir = Set.copyOf(valores);
        assertEquals(valores.size(), sinRepetir.size(), "Valores repetidos en: " + texto);
        return sinRepetir;
    }

    private static Optional<String> opcional(String texto) {
        return Optional.of(texto).filter(t -> !t.isEmpty());
    }

    private static Stream<String[]> filas(String archivo) throws IOException {
        return Files.readAllLines(DIR.resolve(archivo)).stream().skip(1).map(l -> l.split("\t", -1));
    }
}
