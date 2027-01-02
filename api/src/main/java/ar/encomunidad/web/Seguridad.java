package ar.encomunidad.web;

import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.firewall.DefaultRequestRejectedHandler;
import org.springframework.security.web.firewall.RequestRejectedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** Quién puede usar cada ruta. Lo que no está en la lista queda cerrado para todos. */
@Configuration(proxyBeanMethods = false)
class Seguridad {

    private static final String[] LECTURA = {
            "/api/v1/catalogos",
            "/api/v1/localidades",
            "/api/v1/red",
            "/api/v1/relevamiento",
            "/api/v1/instituciones",
            "/api/v1/instituciones/{id}",
            "/api/v1/instituciones/{id}/red",
            "/api/v1/recorridos/situaciones",
            // El contrato y su página. Compose publica solo /api.
            "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**",
            "/actuator/health"};

    @Bean
    SecurityFilterChain permisos(HttpSecurity http, Cuentas cuentas, CsrfTokenRepository csrf,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver errores) throws Exception {
        return http
                .authorizeHttpRequests(rutas -> rutas
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, LECTURA).permitAll()
                        .requestMatchers(HttpMethod.HEAD, LECTURA).permitAll()
                        .requestMatchers("/api/v1/sesion").permitAll()
                        // No modifica nada: es POST para que lo consultado no quede en la dirección (ADR 12).
                        .requestMatchers(HttpMethod.POST, "/api/v1/recorridos/consulta").permitAll()
                        // También con la clave temporal: es lo único que se puede hacer con ella.
                        .requestMatchers(HttpMethod.PUT, "/api/v1/sesion/clave").authenticated()
                        .requestMatchers("/api/v1/recorridos/versiones", "/api/v1/recorridos/versiones/**")
                        .hasRole(Rol.ADMINISTRACION.name())
                        .requestMatchers("/api/v1/usuarios", "/api/v1/usuarios/{id}").hasRole(Rol.ADMINISTRACION.name())
                        .requestMatchers(HttpMethod.POST, "/api/v1/propuestas", "/api/v1/propuestas/{id}/respuesta")
                        .hasRole(Rol.CONSULTA.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/propuestas/mias", "/api/v1/propuestas/{id}")
                        .hasRole(Rol.CONSULTA.name())
                        // Con cualquier cuenta. Quién puede cada cosa depende de a qué institución representa: lo decide el dominio.
                        .requestMatchers("/api/v1/instituciones/{id}/acuerdos", "/api/v1/acuerdos", "/api/v1/acuerdos/**")
                        .hasRole(Rol.CONSULTA.name())
                        .requestMatchers(HttpMethod.GET, "/api/v1/propuestas", "/api/v1/instituciones/{id}/historial")
                        .hasRole(Rol.REVISION.name())
                        .requestMatchers(HttpMethod.POST, "/api/v1/propuestas/{id}/aprobacion",
                                "/api/v1/propuestas/{id}/rechazo", "/api/v1/propuestas/{id}/pedido-de-datos")
                        .hasRole(Rol.REVISION.name())
                        .anyRequest().denyAll())
                .securityContext(c -> c.securityContextRepository(new UsuarioDeLaSesion(cuentas)))
                // La web lee el token de una cookie y lo repite en una cabecera. Otro sitio no puede hacerlo.
                // No se usa csrf.spa(): entrega un token nuevo en cada respuesta que no lo tenga, y al abrir la web, con varios
                // pedidos a la vez, se pisan. Acá lo entrega solo GET /sesion.
                .csrf(c -> c.csrfTokenRepository(csrf).csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                // Los errores salen por ManejoDeErrores, como todos.
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((pedido, respuesta, error) ->
                                errores.resolveException(pedido, respuesta, null, error))
                        .accessDeniedHandler((pedido, respuesta, error) ->
                                errores.resolveException(pedido, respuesta, null, error)))
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .build();
    }

    @Bean
    CsrfTokenRepository csrf(@Value("${server.servlet.session.cookie.secure}") boolean segura) {
        CookieCsrfTokenRepository repositorio = CookieCsrfTokenRepository.withHttpOnlyFalse();
        repositorio.setCookiePath("/");
        repositorio.setCookieCustomizer(cookie -> cookie.secure(segura).sameSite("Strict"));
        return repositorio;
    }

    @Bean
    PasswordEncoder hashDeClaves() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /** Deja pasar el error hasta {@link FallasDeFiltros}, en lugar de responder con la página de Spring. */
    @Bean
    RequestRejectedHandler pedidosRechazados() {
        return new DefaultRequestRejectedHandler();
    }
}
