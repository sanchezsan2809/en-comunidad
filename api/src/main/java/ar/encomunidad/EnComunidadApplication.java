package ar.encomunidad;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/** Sin el usuario que Spring Security inventa al arrancar, cuya clave escribe en el registro. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class EnComunidadApplication {

    public static void main(String[] args) {
        SpringApplication.run(EnComunidadApplication.class, args);
    }
}
