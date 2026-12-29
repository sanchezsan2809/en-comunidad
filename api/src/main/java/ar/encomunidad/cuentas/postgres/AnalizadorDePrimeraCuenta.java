package ar.encomunidad.cuentas.postgres;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

class AnalizadorDePrimeraCuenta extends AbstractFailureAnalyzer<PrimeraCuentaInvalida> {

    @Override
    protected FailureAnalysis analyze(Throwable origen, PrimeraCuentaInvalida causa) {
        return new FailureAnalysis("No se pudo crear la primera cuenta: " + causa.getMessage(),
                "Corregí ENCOMUNIDAD_ADMIN_CORREO y ENCOMUNIDAD_ADMIN_CLAVE, o quitá las dos para arrancar sin cuentas.",
                causa);
    }
}
