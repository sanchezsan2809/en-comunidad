package ar.encomunidad.acuerdos;

import java.util.regex.Pattern;

/** Revisa la forma de lo que se escribe. Si nombra a una persona no se puede detectar: por eso se puede borrar (ADR 14). */
final class Texto {

    static final int CORTO = 200;
    static final int LARGO = 600;
    private static final Pattern ESPACIOS = Pattern.compile("\\s+");

    private Texto() {
    }

    static String limpiar(String nombre, String escrito, int maximo) {
        String texto = escrito == null ? "" : ESPACIOS.matcher(escrito).replaceAll(" ").strip();
        if (texto.isEmpty()) {
            throw AcuerdoRechazado.invalido("Falta " + nombre + ".");
        }
        if (texto.length() > maximo) {
            throw AcuerdoRechazado.invalido("Es demasiado largo " + nombre + ": hasta " + maximo + " caracteres.");
        }
        if (texto.chars().anyMatch(Character::isISOControl)) {
            throw AcuerdoRechazado.invalido("Hay signos que no se pueden guardar en " + nombre + ".");
        }
        return texto;
    }
}
