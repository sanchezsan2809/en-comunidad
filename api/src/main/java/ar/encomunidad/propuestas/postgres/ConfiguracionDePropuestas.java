package ar.encomunidad.propuestas.postgres;

import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.propuestas.EnvioDePropuestas;
import ar.encomunidad.propuestas.Propuestas;
import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ConfiguracionDePropuestas {

    /** El día es el de Pilar, aunque el servidor esté en otra zona horaria. */
    @Bean
    EnvioDePropuestas envioDePropuestas(Directorio directorio, Propuestas propuestas) {
        return new EnvioDePropuestas(directorio, propuestas, Clock.system(ZoneId.of("America/Argentina/Buenos_Aires")));
    }
}
