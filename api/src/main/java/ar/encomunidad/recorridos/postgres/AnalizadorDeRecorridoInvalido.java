package ar.encomunidad.recorridos.postgres;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/** Dice qué archivo está mal al arrancar. En la traza no se vería: los registros omiten los mensajes. */
class AnalizadorDeRecorridoInvalido extends AbstractFailureAnalyzer<RecorridoInvalido> {

    @Override
    protected FailureAnalysis analyze(Throwable origen, RecorridoInvalido causa) {
        return new FailureAnalysis(causa.getMessage(), "Corregí el archivo en api/src/main/resources/recorridos/.", causa);
    }
}
