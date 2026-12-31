package ar.encomunidad.recorridos.postgres;

/** Un archivo de recorrido no se puede usar. */
class RecorridoInvalido extends RuntimeException {

    RecorridoInvalido(String archivo, RuntimeException causa) {
        super("El recorrido \"" + archivo + "\" no es válido: " + causa.getMessage(), causa);
    }
}
