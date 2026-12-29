package ar.encomunidad.web;

import ar.encomunidad.directorio.postgres.NumeroDelMvp;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Las pruebas nombran a las instituciones por su número del MVP, que la API no publica. */
final class Numeros {

    private static final Map<String, String> POR_ID = IntStream.range(0, 1000).mapToObj(String::valueOf)
            .collect(Collectors.toMap(Numeros::id, Function.identity()));

    private Numeros() {
    }

    static String id(String numero) {
        return NumeroDelMvp.aIdentificador(numero).toString();
    }

    static String de(String id) {
        return POR_ID.getOrDefault(id, id);
    }
}
