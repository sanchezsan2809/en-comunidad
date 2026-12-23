package ar.encomunidad.web;

import static ar.encomunidad.web.ErrorDeConsulta.parametroInvalido;

import ar.encomunidad.directorio.BusquedaPorTexto;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Recursero;
import ar.encomunidad.red.Filtros;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.Necesidad;
import ar.encomunidad.red.TipoInstitucion;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Convierte los parámetros en tipos del dominio y rechaza los que no están en el catálogo.
 * Un parámetro ausente llega como {@code null}; uno vacío es un valor inválido.
 */
@Component
class LectorDeParametros {

    private static final String VER_CATALOGOS = "Los valores posibles están en /api/v1/catalogos.";

    private final Directorio directorio;

    LectorDeParametros(Directorio directorio) {
        this.directorio = directorio;
    }

    Optional<Localidad> localidad(String valor) {
        return delCatalogo("localidad", valor, directorio.localidades().stream().filter(l -> l.nombre().equals(valor)));
    }

    /** Clave de un recursero que existe. */
    Optional<String> recursero(String valor) {
        return delCatalogo("recursero", valor,
                directorio.recurseros().stream().map(Recursero::clave).filter(c -> c.equals(valor)));
    }

    /** Condición que combina tipo, necesidad y recursero. */
    Predicate<Institucion> filtro(String tipo, String necesidad, String recursero) {
        return tipo(tipo).map(Filtros::porTipo).orElse(Filtros.ninguno())
                .and(necesidad(necesidad).map(Filtros::porNecesidad).orElse(Filtros.ninguno()))
                .and(recursero(recursero).map(Filtros::porRecursero).orElse(Filtros.ninguno()));
    }

    Predicate<Ficha> busqueda(String q) {
        if (q == null) {
            return f -> true;
        }
        try {
            return new BusquedaPorTexto(q);
        } catch (IllegalArgumentException e) {
            throw parametroInvalido("q", "escribí al menos " + BusquedaPorTexto.LARGO_MINIMO + " caracteres.");
        }
    }

    Predicate<Institucion> conPunto(String valor) {
        return switch (valor) {
            case null -> Filtros.ninguno();
            case "true" -> Filtros.conPunto();
            case "false" -> Filtros.conPunto().negate();
            default -> throw parametroInvalido("conPunto", "tiene que ser true o false.");
        };
    }

    boolean esRadio(String alcance) {
        return switch (alcance) {
            case "radio" -> true;
            case "localidad" -> false;
            default -> throw parametroInvalido("alcance", "tiene que ser localidad o radio.");
        };
    }

    private Optional<TipoInstitucion> tipo(String valor) {
        return delCatalogo("tipo", valor, directorio.fichas().stream()
                .map(f -> f.institucion().tipo()).filter(t -> t.nombre().equals(valor)));
    }

    private Optional<Necesidad> necesidad(String valor) {
        return delCatalogo("necesidad", valor, Arrays.stream(Necesidad.values()).filter(n -> n.name().equals(valor)));
    }

    private static <T> Optional<T> delCatalogo(String parametro, String valor, Stream<T> coincidencias) {
        if (valor == null) {
            return Optional.empty();
        }
        return Optional.of(coincidencias.findFirst().orElseThrow(() ->
                parametroInvalido(parametro, "\"" + valor + "\" no está en el catálogo. " + VER_CATALOGOS)));
    }
}
