package ar.encomunidad.recorridos;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Un recorrido para una escuela: sin los pasos que no corresponden y con los organismos de cada uno. */
public record RecorridoLocal(Recorrido recorrido, List<PasoLocal> pasos) {

    /**
     * @param dependeDe  lo que no se contestó y decide si el paso corresponde
     * @param resolucion vacía si el paso no pide recurrir a nadie
     */
    public record PasoLocal(Paso paso, Set<Pregunta> dependeDe, Optional<Resolucion> resolucion) {
    }
}
