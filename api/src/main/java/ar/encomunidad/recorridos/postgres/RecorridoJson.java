package ar.encomunidad.recorridos.postgres;

import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.recorridos.Condicion;
import ar.encomunidad.recorridos.Cuidado;
import ar.encomunidad.recorridos.Edad;
import ar.encomunidad.recorridos.EstadoDeRecorrido;
import ar.encomunidad.recorridos.Paso;
import ar.encomunidad.recorridos.Recorrido;
import ar.encomunidad.recorridos.Situacion;
import ar.encomunidad.red.Funcion;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Un archivo de {@code resources/recorridos/}. El orden de los pasos es el del archivo. */
record RecorridoJson(SituacionJson situacion, int version, FuenteJson fuente, List<PasoJson> pasos, List<CuidadoJson> cuidados) {

    record SituacionJson(String codigo, String nombre, String aclaracion) {
    }

    record FuenteJson(String nombre, String enlace, String fecha) {
    }

    record PasoJson(String accion, int pagina, Edad edad, Gestion gestion, Boolean conEquipoDeOrientacion, String destino,
            List<String> tenerAMano) {
    }

    record CuidadoJson(String texto, int pagina) {
    }

    /** Siempre un borrador: un archivo no puede decir que alguien lo validó. */
    Recorrido aRecorrido(Map<String, Funcion> funciones) {
        List<Paso> enOrden = new ArrayList<>();
        for (PasoJson p : pasos) {
            enOrden.add(new Paso(enOrden.size() + 1, p.accion, p.pagina,
                    new Condicion(Optional.ofNullable(p.edad), Optional.ofNullable(p.gestion),
                            Optional.ofNullable(p.conEquipoDeOrientacion)),
                    Optional.ofNullable(p.destino).map(codigo -> funcion(codigo, funciones)),
                    p.tenerAMano == null ? List.of() : p.tenerAMano));
        }
        return new Recorrido(new Situacion(situacion.codigo, situacion.nombre, Optional.ofNullable(situacion.aclaracion)), version,
                EstadoDeRecorrido.BORRADOR,
                new Fuente(fuente.nombre, Optional.ofNullable(fuente.enlace).map(URI::create),
                        Optional.ofNullable(fuente.fecha).map(Fecha::new)),
                Optional.empty(), enOrden,
                cuidados == null ? List.of() : cuidados.stream().map(c -> new Cuidado(c.texto, c.pagina)).toList());
    }

    private static Funcion funcion(String codigo, Map<String, Funcion> funciones) {
        if (!funciones.containsKey(codigo)) {
            throw new IllegalArgumentException("La función \"" + codigo + "\" no está en el catálogo");
        }
        return funciones.get(codigo);
    }
}
