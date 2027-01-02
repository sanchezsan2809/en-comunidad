package ar.encomunidad.recorridos;

import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Organismo;
import ar.encomunidad.directorio.QuienesCumplen;
import ar.encomunidad.recorridos.Resolucion.Resultado;
import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Localidad;
import java.util.List;
import java.util.Optional;

/** Busca quién cumple una función para una localidad. Lee las fichas una vez: sirve para una sola consulta. */
final class ResolutorDeOrganismos {

    private final Directorio directorio;
    private final QuienesCumplen quienes;

    ResolutorDeOrganismos(Directorio directorio) {
        this.directorio = directorio;
        this.quienes = new QuienesCumplen(directorio.fichas());
    }

    Resolucion quienCumple(Funcion funcion, Localidad localidad) {
        List<Organismo> enLaLocalidad = quienes.enLaLocalidad(funcion, localidad);
        if (!enLaLocalidad.isEmpty()) {
            return new Resolucion(Resultado.EN_LA_LOCALIDAD, funcion, enLaLocalidad);
        }
        // Antes que el respaldo: el respaldo corresponde donde no hay nadie, y un territorio sin informar no lo prueba.
        List<Organismo> sinTerritorio = quienes.sinTerritorio(funcion);
        if (!sinTerritorio.isEmpty()) {
            return new Resolucion(Resultado.SIN_TERRITORIO, funcion, sinTerritorio);
        }
        Optional<Funcion> respaldo = directorio.respaldo(funcion);
        List<Organismo> porRespaldo = respaldo.map(r -> quienes.enLaLocalidad(r, localidad))
                .filter(encontrados -> !encontrados.isEmpty())
                .or(() -> respaldo.map(quienes::sinTerritorio))
                .orElse(List.of());
        return new Resolucion(porRespaldo.isEmpty() ? Resultado.FALTA_CARGAR : Resultado.POR_RESPALDO, funcion, porRespaldo);
    }
}
