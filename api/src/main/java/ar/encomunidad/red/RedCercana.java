package ar.encomunidad.red;

import java.util.List;

/**
 * Resultado de una consulta.
 *
 * @param principales una sede por servicio esencial: la más cercana si se puede medir
 * @param otrasSedes  las demás sedes de los servicios esenciales
 * @param efectores   el resto de las instituciones dentro del alcance y los filtros
 */
public record RedCercana(List<Efector> principales, List<Efector> otrasSedes, List<Efector> efectores) {

    public RedCercana {
        principales = List.copyOf(principales);
        otrasSedes = List.copyOf(otrasSedes);
        efectores = List.copyOf(efectores);
    }
}
