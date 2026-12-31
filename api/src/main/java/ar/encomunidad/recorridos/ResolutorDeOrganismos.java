package ar.encomunidad.recorridos;

import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.recorridos.Resolucion.Resultado;
import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Localidad;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Busca quién cumple una función para una localidad. Lee las fichas una vez: sirve para una sola consulta. */
final class ResolutorDeOrganismos {

    private final Directorio directorio;
    private final List<Ficha> fichas;

    ResolutorDeOrganismos(Directorio directorio) {
        this.directorio = directorio;
        this.fichas = directorio.fichas();
    }

    Resolucion quienCumple(Funcion funcion, Localidad localidad) {
        List<Organismo> enLaLocalidad = organismos(funcion, c -> c.atiende(localidad));
        if (!enLaLocalidad.isEmpty()) {
            return new Resolucion(Resultado.EN_LA_LOCALIDAD, funcion, enLaLocalidad);
        }
        // Antes que el respaldo: el respaldo corresponde donde no hay nadie, y un territorio sin informar no lo prueba.
        List<Organismo> sinTerritorio = organismos(funcion, c -> !c.territorioInformado());
        if (!sinTerritorio.isEmpty()) {
            return new Resolucion(Resultado.SIN_TERRITORIO, funcion, sinTerritorio);
        }
        Optional<Funcion> respaldo = directorio.respaldo(funcion);
        List<Organismo> porRespaldo = respaldo.map(r -> organismos(r, c -> c.atiende(localidad)))
                .filter(encontrados -> !encontrados.isEmpty())
                .or(() -> respaldo.map(r -> organismos(r, c -> !c.territorioInformado())))
                .orElse(List.of());
        return new Resolucion(porRespaldo.isEmpty() ? Resultado.FALTA_CARGAR : Resultado.POR_RESPALDO, funcion, porRespaldo);
    }

    private List<Organismo> organismos(Funcion funcion, Predicate<Cobertura> territorio) {
        return fichas.stream()
                .flatMap(f -> f.coberturas().stream()
                        .filter(c -> c.estaVigente() && c.funcion().codigo().equals(funcion.codigo()) && territorio.test(c))
                        .map(c -> new Organismo(f, c)))
                .toList();
    }
}
