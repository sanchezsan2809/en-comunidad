package ar.encomunidad.registro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import ar.encomunidad.BaseDePrueba;
import jakarta.persistence.EntityManager;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.Order;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Los errores de PostgreSQL citan el valor que falló. No tiene que llegar a ningún registro ni a la respuesta. */
@SpringBootTest(properties = "encomunidad.directorio.ruta=classpath:directorio-demo.json")
@AutoConfigureMockMvc
@Import({BaseDePrueba.class, SinValoresTest.Fallas.class})
@ExtendWith(OutputCaptureExtension.class)
class SinValoresTest {

    private static final String MARCA = "persona-ficticia-0230";

    @Autowired
    private MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {"formato", "repetida", "vacia"})
    @DisplayName("Un error de la base se registra con su tipo y su SQLSTATE, sin el valor que falló")
    void errorDeLaBase(String falla, CapturedOutput salida) throws Exception {
        MockHttpServletResponse respuesta = mvc.perform(get("/prueba/" + falla)).andReturn().getResponse();
        assertEquals(500, respuesta.getStatus());
        assertFalse(respuesta.getContentAsString(StandardCharsets.UTF_8).contains(MARCA));
        assertTrue(salida.getAll().contains("Error inesperado"), "el error se registra");
        assertTrue(salida.getAll().contains("[SQLSTATE 2"), "con lo necesario para encontrar la causa");
        assertTrue(salida.getAll().contains("SinValoresTest"), "y con la traza");
        assertFalse(salida.getAll().contains(MARCA), "la API no registra el valor");
        String base = BaseDePrueba.registros();
        assertTrue(base.contains("ready to accept connections"), "la base sí registra su funcionamiento");
        assertFalse(base.contains(MARCA), "la base no registra el valor");
    }

    @TestComponent
    @RestController
    static class Fallas {

        private final EntityManager base;

        Fallas(EntityManager base) {
            this.base = base;
        }

        /** Estas rutas no están en la lista de la aplicación. */
        @Bean
        @Order(0)
        static SecurityFilterChain permisosDePrueba(HttpSecurity http) throws Exception {
            return http.securityMatcher("/prueba/**").authorizeHttpRequests(r -> r.anyRequest().permitAll()).build();
        }

        @Transactional
        @GetMapping("/prueba/{falla}")
        public void fallar(@PathVariable String falla) {
            String fuente = "insert into fuente (id, nombre, enlace) values (gen_random_uuid(), '" + MARCA + "', ";
            switch (falla) {
                case "formato" -> base.createNativeQuery("select cast('" + MARCA + "' as uuid)").getResultList();
                case "repetida" -> {
                    base.createNativeQuery(fuente + "null)").executeUpdate();
                    base.createNativeQuery(fuente + "null)").executeUpdate();
                }
                default -> base.createNativeQuery(fuente + "'" + MARCA + "')").executeUpdate();
            }
        }
    }
}
