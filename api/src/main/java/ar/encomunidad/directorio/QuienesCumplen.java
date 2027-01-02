package ar.encomunidad.directorio;

import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Localidad;
import java.util.List;
import java.util.function.Predicate;

/**
 * Quiénes cumplen cada función. Una cobertura descartada no cuenta. Es la misma búsqueda para los recorridos y para saber
 * qué falta relevar: si fueran dos, podrían contradecirse.
 *
 * <p>Lee las fichas una vez: sirve para una sola consulta.
 */
public final class QuienesCumplen {

    private final List<Ficha> fichas;

    public QuienesCumplen(List<Ficha> fichas) {
        this.fichas = List.copyOf(fichas);
    }

    public List<Organismo> la(Funcion funcion) {
        return buscar(funcion, c -> true);
    }

    public List<Organismo> enLaLocalidad(Funcion funcion, Localidad localidad) {
        return buscar(funcion, c -> c.atiende(localidad));
    }

    /** No se sabe qué localidades atienden. No significa «todo Pilar». */
    public List<Organismo> sinTerritorio(Funcion funcion) {
        return buscar(funcion, c -> !c.territorioInformado());
    }

    private List<Organismo> buscar(Funcion funcion, Predicate<Cobertura> territorio) {
        return fichas.stream()
                .flatMap(f -> f.coberturas().stream()
                        .filter(c -> c.estaVigente() && c.funcion().codigo().equals(funcion.codigo()) && territorio.test(c))
                        .map(c -> new Organismo(f, c)))
                .toList();
    }
}
