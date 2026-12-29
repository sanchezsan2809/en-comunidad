package ar.encomunidad.registro;

import ch.qos.logback.classic.pattern.ThrowableProxyConverter;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.StackTraceElementProxy;
import ch.qos.logback.classic.spi.ThrowableProxy;
import java.sql.SQLException;

/**
 * Escribe las excepciones sin su mensaje: PostgreSQL y otras librerías citan ahí el valor que falló, que puede ser un
 * contacto o una clave. Quedan el tipo, el SQLSTATE y la traza, que alcanzan para
 * encontrar la causa.
 *
 * <p>Vale para todo el registro (ver logback-spring.xml), no solo para los errores que atiende la API.
 */
public class ExcepcionSinMensaje extends ThrowableProxyConverter {

    @Override
    protected String throwableProxyToString(IThrowableProxy excepcion) {
        StringBuilder texto = new StringBuilder();
        for (IThrowableProxy e = excepcion; e != null; e = e.getCause()) {
            texto.append(e == excepcion ? "" : "Causada por: ").append(e.getClassName());
            if (e instanceof ThrowableProxy original && original.getThrowable() instanceof SQLException sql) {
                texto.append(" [SQLSTATE ").append(sql.getSQLState()).append(']');
            }
            texto.append(System.lineSeparator());
            StackTraceElementProxy[] traza = e.getStackTraceElementProxyArray();
            int propias = traza.length - e.getCommonFrames();
            for (int n = 0; n < propias; n++) {
                texto.append('\t').append(traza[n].getSTEAsString()).append(System.lineSeparator());
            }
        }
        return texto.toString();
    }
}
