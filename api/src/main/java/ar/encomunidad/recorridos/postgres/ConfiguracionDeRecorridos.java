package ar.encomunidad.recorridos.postgres;

import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.recorridos.ConsultaDeRecorrido;
import ar.encomunidad.recorridos.Recorridos;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ConfiguracionDeRecorridos {

    @Bean
    ConsultaDeRecorrido consultaDeRecorrido(Recorridos recorridos, Directorio directorio) {
        return new ConsultaDeRecorrido(recorridos, directorio);
    }
}
