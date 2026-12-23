package ar.encomunidad.directorio.archivo;

import ar.encomunidad.directorio.Directorio;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ConfiguracionDelDirectorio {

    @Bean
    Directorio directorio(@Value("${encomunidad.directorio.ruta}") String ruta) {
        return DirectorioEnArchivo.leer(ruta);
    }
}
