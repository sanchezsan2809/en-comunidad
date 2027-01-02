package ar.encomunidad.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.net.URI;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@PruebaHttp
class ErroresTest {

    @Autowired
    private MockMvc mvc;

    @ParameterizedTest
    @CsvSource({
            "/api/v1/instituciones, q, a",
            "/api/v1/instituciones, q, ' a '",
            "/api/v1/instituciones, q, ''",
            "/api/v1/instituciones, localidad, norte",
            "/api/v1/instituciones, tipo, Kioscos",
            "/api/v1/instituciones, necesidad, salud",
            "/api/v1/instituciones, necesidad, ''",
            "/api/v1/instituciones, recursero, otro",
            "/api/v1/instituciones, conPunto, quizas",
            "/api/v1/instituciones/{id}/red, alcance, 10",
            "/api/v1/instituciones/{id}/red, tipo, Kioscos",
            "/api/v1/instituciones/{id}/red, necesidad, Salud",
            "/api/v1/instituciones/{id}/red, recursero, otro",
            "/api/v1/red, localidad, Oeste",
            "/api/v1/relevamiento, localidad, Oeste",
            "/api/v1/relevamiento, localidad, ''",
            "/api/v1/red, tipo, Kioscos",
            "/api/v1/red, necesidad, VIVIENDA",
            "/api/v1/red, recursero, otro"})
    @DisplayName("Un parámetro inválido o fuera del catálogo responde 400 y nombra el parámetro")
    void parametroInvalido(String ruta, String parametro, String valor) throws Exception {
        esProblema(get(ruta.replace("{id}", Numeros.id("6"))).param(parametro, valor), 400, "parametro-invalido", "\"" + parametro + "\"");
    }

    @ParameterizedTest
    @CsvSource({"/api/v1/instituciones/7d8a1c1e-0000-4000-8000-000000000000", "/api/v1/instituciones/abc/red",
            "/api/v1/instituciones/7", "/api/v1/instituciones/1-1-1-1-1"})
    @DisplayName("Una institución que no existe responde 404, también con un número del MVP")
    void institucionInexistente(String ruta) throws Exception {
        esProblema(get(ruta), 404, "institucion-inexistente", "institución");
    }

    @Test
    @DisplayName("Un radio desde una sede sin coordenadas responde 422")
    void sedeSinCoordenadas() throws Exception {
        esProblema(get("/api/v1/instituciones/{id}/red", Numeros.id("8")).param("alcance", "radio"), 422, "sede-sin-coordenadas",
                "coordenadas");
    }

    @Test
    @DisplayName("Los errores que detecta Spring también salen en español y con código")
    void erroresDelFramework() throws Exception {
        esProblema(put("/api/v1/sesion").with(csrf()), 405, "metodo-no-permitido", "no admite");
        esProblema(post("/api/v1/sesion").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{"), 400,
                "pedido-invalido", "interpretar");
    }

    @Test
    @DisplayName("Lo que no se habilitó queda cerrado: sin sesión no se sabe si una ruta existe")
    void cerradoPorDefecto() throws Exception {
        esProblema(get("/api/v1/nada"), 401, "sin-sesion", "ingresar");
        esProblema(post("/api/v1/red").with(csrf()), 401, "sin-sesion", "ingresar");
        esProblema(get("/actuator"), 401, "sin-sesion", "ingresar");
    }

    @Test
    @DisplayName("Una dirección mal formada se rechaza con el mismo formato")
    void direccionMalFormada() throws Exception {
        esProblema(get(URI.create("/api/v1//catalogos")), 400, "pedido-invalido", "interpretar");
    }

    /** Lo que hace la web: repetir en la cabecera el valor de la cookie. */
    private static RequestPostProcessor csrf() {
        return pedido -> {
            pedido.setCookies(new Cookie("XSRF-TOKEN", "el-mismo"));
            pedido.addHeader("X-XSRF-TOKEN", "el-mismo");
            return pedido;
        };
    }

    private void esProblema(RequestBuilder pedido, int estado, String codigo, String enElDetalle) throws Exception {
        mvc.perform(pedido)
                .andExpect(status().is(estado))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(estado))
                .andExpect(jsonPath("$.codigo").value(codigo))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").value(containsString(enElDetalle)))
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(content().string(not(containsString("Exception"))))
                .andExpect(content().string(not(containsString("ar.encomunidad"))));
    }
}
