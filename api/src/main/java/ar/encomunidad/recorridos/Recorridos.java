package ar.encomunidad.recorridos;

import java.util.List;

public interface Recorridos {

    /**
     * Todas las versiones, por situación y versión. No hay forma de pedir una sola: así la situación consultada no llega a
     * la base, y no puede quedar en sus registros (ADR 12).
     */
    List<Recorrido> todos();
}
