package ar.encomunidad.recorridos;

import ar.encomunidad.red.Funcion;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * @param clave      la misma en todas las versiones que salen de la misma: permite saber qué cambió aunque el paso se mueva
 * @param pagina     la impresa en la fuente, no la del archivo
 * @param destino    la función a la que hay que recurrir. Qué organismo la cumple depende de la escuela
 * @param tenerAMano qué conviene saber antes de llamar. Se muestra; no se carga en la aplicación
 */
public record Paso(UUID clave, int orden, String accion, int pagina, Condicion condicion, Optional<Funcion> destino,
        List<String> tenerAMano) {

    public Paso {
        Objects.requireNonNull(clave, "clave");
        Objects.requireNonNull(condicion, "condicion");
        Objects.requireNonNull(destino, "destino");
        tenerAMano = List.copyOf(tenerAMano);
        if (accion.isBlank() || tenerAMano.stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("Un paso no puede tener textos en blanco");
        }
        if (pagina < 1) {
            throw new IllegalArgumentException("Un paso tiene que decir de qué página sale");
        }
    }

    /** Uno que no viene de otra versión. */
    public Paso(int orden, String accion, int pagina, Condicion condicion, Optional<Funcion> destino, List<String> tenerAMano) {
        this(UUID.randomUUID(), orden, accion, pagina, condicion, destino, tenerAMano);
    }

    /** Si dice lo mismo, sin mirar en qué lugar está. */
    boolean diceLoMismoQue(Paso otro) {
        return accion.equals(otro.accion) && pagina == otro.pagina && condicion.equals(otro.condicion)
                && destino.equals(otro.destino) && tenerAMano.equals(otro.tenerAMano);
    }
}
