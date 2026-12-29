package ar.encomunidad.directorio;

import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Necesidad;
import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Busca un texto en los datos generales de la ficha, sin distinguir mayúsculas ni tildes, como el MVP.
 * No mira los contactos: así no se puede averiguar de quién es un teléfono.
 */
public final class BusquedaPorTexto implements Predicate<Ficha> {

    public static final int LARGO_MINIMO = 2;

    private static final Pattern TILDES = Pattern.compile("[\\u0300-\\u036f]");

    private final String buscado;

    /** @throws IllegalArgumentException si el texto tiene menos de {@value #LARGO_MINIMO} caracteres */
    public BusquedaPorTexto(String texto) {
        this.buscado = normalizar(texto.strip());
        if (buscado.length() < LARGO_MINIMO) {
            throw new IllegalArgumentException("La búsqueda necesita al menos " + LARGO_MINIMO + " caracteres");
        }
    }

    @Override
    public boolean test(Ficha ficha) {
        Institucion i = ficha.institucion();
        String texto = String.join(" ",
                i.nombre(),
                ficha.direccion().orElse(""),
                i.localidad().nombre(),
                i.necesidades().stream().sorted().map(Necesidad::etiqueta).collect(Collectors.joining(" ")),
                String.join(" ", ficha.alias()),
                i.funciones().stream().map(Funcion::nombre).sorted().collect(Collectors.joining(" ")));
        return normalizar(texto).contains(buscado);
    }

    static String normalizar(String texto) {
        return TILDES.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
    }
}
