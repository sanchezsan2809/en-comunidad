package ar.encomunidad.cuentas;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Reglas de las claves. Se pide largo y no símbolos: es lo que las hace difíciles de adivinar. */
public final class Clave {

    public static final int MINIMO = 12;
    /** bcrypt ignora lo que pase de ahí. */
    private static final int MAXIMO_EN_BYTES = 72;

    /** Sin 0, 1, i, l ni o, que se confunden al copiarla a mano. */
    private static final String SIGNOS = "23456789abcdefghjkmnpqrstuvwxyz";
    private static final SecureRandom AZAR = new SecureRandom();

    private Clave() {
    }

    public static boolean esValida(String clave) {
        return clave != null
                && clave.codePointCount(0, clave.length()) >= MINIMO
                && clave.getBytes(StandardCharsets.UTF_8).length <= MAXIMO_EN_BYTES
                && !clave.isBlank();
    }

    /** Cuatro grupos de cuatro signos al azar: unos 79 bits. */
    public static String temporal() {
        return IntStream.range(0, 4)
                .mapToObj(grupo -> AZAR.ints(4, 0, SIGNOS.length())
                        .mapToObj(n -> String.valueOf(SIGNOS.charAt(n)))
                        .collect(Collectors.joining()))
                .collect(Collectors.joining("-"));
    }
}
