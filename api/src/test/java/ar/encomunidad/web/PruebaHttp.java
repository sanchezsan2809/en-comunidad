package ar.encomunidad.web;

import ar.encomunidad.BaseDePrueba;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

/** Levanta la aplicación con la demostración en PostgreSQL, aunque la máquina tenga configurado otro directorio. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "encomunidad.directorio.ruta=classpath:directorio-demo.json")
@AutoConfigureMockMvc
@Import(BaseDePrueba.class)
@interface PruebaHttp {
}
