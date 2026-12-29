package ar.encomunidad;

import org.springframework.boot.SpringApplication;

/**
 * Para desarrollar: {@code ./mvnw spring-boot:test-run} levanta la API con una base temporal en Docker, que se borra al
 * terminar.
 */
public class EnComunidadDePrueba {

    public static void main(String[] args) {
        SpringApplication.from(EnComunidadApplication::main).with(BaseDePrueba.class).run(args);
    }
}
