package ar.encomunidad.recorridos;

/** Algo a tener en cuenta durante todo el recorrido, no en un paso. */
public record Cuidado(String texto, int pagina) {

    public Cuidado {
        if (texto.isBlank() || pagina < 1) {
            throw new IllegalArgumentException("Un cuidado tiene un texto y la página de la que sale");
        }
    }
}
