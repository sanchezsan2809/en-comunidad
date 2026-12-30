package ar.encomunidad.propuestas;

import ar.encomunidad.cuentas.Correo;
import ar.encomunidad.directorio.Campo;
import java.util.Optional;
import java.util.regex.Pattern;

/** Revisa la forma de lo que se escribe. Si nombra a una persona solo puede verlo quien revisa (ADR 14). */
final class Texto {

    private static final int CORTO = 200;
    private static final int LARGO = 600;
    private static final Pattern ESPACIOS = Pattern.compile("\\s+");
    /** Tres dígitos o más, porque hay líneas como el 107, y un interno opcional. */
    private static final Pattern TELEFONO =
            Pattern.compile("(?=(\\D*\\d){3})[0-9+()/. -]{3,40}(int\\.? ?\\d{1,6})?", Pattern.CASE_INSENSITIVE);
    private static final Pattern INSTAGRAM =
            Pattern.compile("(@|https://(www\\.)?instagram\\.com/)[A-Za-z0-9._]{1,30}/?");

    private Texto() {
    }

    static String corto(String nombre, String escrito) {
        return limpiar(nombre, escrito, CORTO);
    }

    static String largo(String nombre, String escrito) {
        return limpiar(nombre, escrito, LARGO);
    }

    static Optional<String> opcional(String nombre, Optional<String> escrito) {
        return escrito.filter(e -> !e.isBlank()).map(e -> corto(nombre, e));
    }

    static String de(Campo campo, String escrito) {
        return switch (campo) {
            case TELEFONO -> conForma(TELEFONO, corto("el teléfono", escrito),
                    "Eso no parece un teléfono: escribí solo el número y, si hace falta, «int.» y el interno.");
            case INSTAGRAM -> conForma(INSTAGRAM, corto("la cuenta de Instagram", escrito),
                    "Escribí la cuenta de Instagram con @ o su dirección completa.");
            case CORREO -> Correo.normalizar(escrito)
                    .orElseThrow(() -> PropuestaRechazada.invalida("Eso no parece un correo."));
            default -> largo("el valor", escrito);
        };
    }

    private static String conForma(Pattern forma, String texto, String mensaje) {
        if (!forma.matcher(texto).matches()) {
            throw PropuestaRechazada.invalida(mensaje);
        }
        return texto;
    }

    private static String limpiar(String nombre, String escrito, int maximo) {
        String texto = escrito == null ? "" : ESPACIOS.matcher(escrito).replaceAll(" ").strip();
        if (texto.isEmpty()) {
            throw PropuestaRechazada.invalida("Falta " + nombre + ".");
        }
        if (texto.length() > maximo) {
            throw PropuestaRechazada.invalida("Es demasiado largo " + nombre + ": hasta " + maximo + " caracteres.");
        }
        if (texto.chars().anyMatch(Character::isISOControl)) {
            throw PropuestaRechazada.invalida("Hay signos que no se pueden guardar en " + nombre + ".");
        }
        return texto;
    }
}
