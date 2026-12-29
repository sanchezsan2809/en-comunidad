package ar.encomunidad.directorio.postgres;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Identificador de las fichas que vienen del MVP. Sale siempre igual del mismo número, para que volver a cargar el
 * directorio no rompa los enlaces ni «Mi red» (ADR 7).
 */
public final class NumeroDelMvp {

    /** No se puede cambiar: cambiaría el identificador de todas las fichas. */
    private static final String PREFIJO = "en-comunidad/institucion/";

    private NumeroDelMvp() {
    }

    public static UUID aIdentificador(String numero) {
        return UUID.nameUUIDFromBytes((PREFIJO + numero).getBytes(StandardCharsets.UTF_8));
    }
}
