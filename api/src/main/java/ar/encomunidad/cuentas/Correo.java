package ar.encomunidad.cuentas;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** Con qué se ingresa. Comprueba la forma: que exista lo sabe quien da de alta la cuenta. */
public final class Correo {

    private static final int MAXIMO = 254;
    private static final Pattern FORMA = Pattern.compile("[!-~&&[^@]]+@[!-~&&[^@.]]+(\\.[!-~&&[^@.]]+)+");

    private Correo() {
    }

    /** En minúsculas y sin espacios alrededor. Vacío si no parece un correo. */
    public static Optional<String> normalizar(String escrito) {
        return Optional.ofNullable(escrito)
                .map(c -> c.strip().toLowerCase(Locale.ROOT))
                .filter(c -> c.length() <= MAXIMO && FORMA.matcher(c).matches());
    }
}
