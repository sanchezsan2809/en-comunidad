package ar.encomunidad.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

/** Levanta la aplicación con la demostración, aunque la máquina tenga configurado otro directorio. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = "encomunidad.directorio.ruta=classpath:directorio-demo.json")
@AutoConfigureMockMvc
@interface PruebaHttp {
}
