package ar.encomunidad.recorridos.postgres;

import ar.encomunidad.auditoria.HistorialDeRecorridos;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.recorridos.ConsultaDeRecorrido;
import ar.encomunidad.recorridos.EdicionDeRecorridos;
import ar.encomunidad.recorridos.Recorridos;
import ar.encomunidad.recorridos.Transaccion;
import ar.encomunidad.recorridos.VersionesDeRecorridos;
import java.time.Clock;
import java.time.ZoneId;
import java.util.function.Supplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration(proxyBeanMethods = false)
class ConfiguracionDeRecorridos {

    /** El día es el de Pilar, aunque el servidor esté en otra zona horaria. */
    private static final Clock RELOJ = Clock.system(ZoneId.of("America/Argentina/Buenos_Aires"));

    @Bean
    ConsultaDeRecorrido consultaDeRecorrido(Recorridos recorridos, Directorio directorio) {
        return new ConsultaDeRecorrido(recorridos, directorio);
    }

    @Bean
    EdicionDeRecorridos edicionDeRecorridos(VersionesDeRecorridos versiones, Directorio directorio,
            HistorialDeRecorridos historial, TransactionTemplate transaccion) {
        return new EdicionDeRecorridos(versiones, directorio, historial, new Transaccion() {
            @Override
            public <T> T ejecutar(Supplier<T> pasos) {
                return transaccion.execute(estado -> pasos.get());
            }
        }, RELOJ);
    }
}
