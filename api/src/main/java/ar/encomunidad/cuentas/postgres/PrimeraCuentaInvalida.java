package ar.encomunidad.cuentas.postgres;

/** Las variables de la primera cuenta no se pueden usar. El mensaje dice cuál corregir, sin mostrar su valor. */
class PrimeraCuentaInvalida extends RuntimeException {

    PrimeraCuentaInvalida(String problema) {
        super(problema);
    }
}
