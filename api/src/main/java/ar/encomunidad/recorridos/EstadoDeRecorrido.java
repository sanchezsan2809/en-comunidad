package ar.encomunidad.recorridos;

public enum EstadoDeRecorrido {
    /** Falta que alguien del Programa lo valide. */
    BORRADOR,
    PUBLICADO,
    RETIRADO;

    /** No se vuelve atrás: para corregir uno publicado se hace otra versión. */
    public boolean puedePasarA(EstadoDeRecorrido otro) {
        return switch (this) {
            case BORRADOR -> otro == PUBLICADO;
            case PUBLICADO -> otro == RETIRADO;
            case RETIRADO -> false;
        };
    }
}
