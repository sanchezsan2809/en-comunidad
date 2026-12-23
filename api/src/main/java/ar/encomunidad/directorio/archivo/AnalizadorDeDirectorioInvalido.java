package ar.encomunidad.directorio.archivo;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/** Muestra los problemas del directorio como un mensaje legible al arrancar, en lugar de una traza. */
class AnalizadorDeDirectorioInvalido extends AbstractFailureAnalyzer<DirectorioInvalidoException> {

    @Override
    protected FailureAnalysis analyze(Throwable origen, DirectorioInvalidoException causa) {
        return new FailureAnalysis(causa.getMessage(),
                "Corregí los datos y volvé a generar el archivo con herramientas/exportar-directorio.cjs, "
                        + "o revisá la variable ENCOMUNIDAD_DIRECTORIO_RUTA.", causa);
    }
}
