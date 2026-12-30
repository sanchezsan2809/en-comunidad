package ar.encomunidad.propuestas.postgres;

import ar.encomunidad.auditoria.Historial;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.EdicionDelDirectorio;
import ar.encomunidad.propuestas.EnvioDePropuestas;
import ar.encomunidad.propuestas.Propuestas;
import ar.encomunidad.propuestas.RevisionDePropuestas;
import ar.encomunidad.propuestas.Transaccion;
import java.time.Clock;
import java.time.ZoneId;
import java.util.function.Supplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration(proxyBeanMethods = false)
class ConfiguracionDePropuestas {

    /** El día es el de Pilar, aunque el servidor esté en otra zona horaria. */
    private static final Clock RELOJ = Clock.system(ZoneId.of("America/Argentina/Buenos_Aires"));

    @Bean
    EnvioDePropuestas envioDePropuestas(Directorio directorio, Propuestas propuestas) {
        return new EnvioDePropuestas(directorio, propuestas, RELOJ);
    }

    @Bean
    RevisionDePropuestas revisionDePropuestas(Propuestas propuestas, EdicionDelDirectorio directorio, Historial historial,
            TransactionTemplate transaccion) {
        return new RevisionDePropuestas(propuestas, directorio, historial, new Transaccion() {
            @Override
            public <T> T ejecutar(Supplier<T> pasos) {
                return transaccion.execute(estado -> pasos.get());
            }
        }, RELOJ);
    }
}
