package ar.encomunidad.red;

import java.util.List;

/**
 * Resultado de una consulta.
 *
 * @param principales las primeras en al menos una función siempre visible: la sede más cercana si se puede medir
 * @param otrasSedes  las demás que cumplen una función siempre visible
 * @param efectores   el resto de las instituciones dentro del alcance y los filtros
 */
public record RedCercana(List<Efector> principales, List<Efector> otrasSedes, List<Efector> efectores) {

    public RedCercana {
        principales = List.copyOf(principales);
        otrasSedes = List.copyOf(otrasSedes);
        efectores = List.copyOf(efectores);
    }
}
