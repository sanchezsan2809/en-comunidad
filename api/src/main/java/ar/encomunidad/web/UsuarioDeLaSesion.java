package ar.encomunidad.web;

import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpRequestResponseHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;

/**
 * La sesión guarda solo el id de la cuenta. El rol y el estado se leen en cada pedido, así un cambio rige enseguida.
 * Consultar el directorio también la renueva, pero nunca crea una.
 */
class UsuarioDeLaSesion implements SecurityContextRepository {

    /** Spring Session copia este atributo a una columna, con la que se cierran todas las sesiones de una cuenta. */
    private static final String ID = FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME;

    private final Cuentas cuentas;

    UsuarioDeLaSesion(Cuentas cuentas) {
        this.cuentas = cuentas;
    }

    /** Siempre en una sesión nueva: un identificador conocido de antes no sirve para entrar. */
    static void abrir(HttpServletRequest pedido, Usuario usuario) {
        cerrar(pedido);
        pedido.getSession(true).setAttribute(ID, usuario.id().toString());
    }

    static void cerrar(HttpServletRequest pedido) {
        Optional.ofNullable(pedido.getSession(false)).ifPresent(HttpSession::invalidate);
    }

    @Override
    @SuppressWarnings("deprecation")
    public SecurityContext loadContext(HttpRequestResponseHolder intercambio) {
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        id(intercambio.getRequest()).flatMap(cuentas::porId).filter(Usuario::activo).ifPresent(usuario ->
                contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(usuario, null, roles(usuario))));
        return contexto;
    }

    @Override
    public void saveContext(SecurityContext contexto, HttpServletRequest pedido, HttpServletResponse respuesta) {
        // Lo que se guarda es el id, al ingresar.
    }

    @Override
    public boolean containsContext(HttpServletRequest pedido) {
        return id(pedido).isPresent();
    }

    /** Todos los que incluye el suyo. Con la clave temporal, ninguno. */
    private static List<SimpleGrantedAuthority> roles(Usuario usuario) {
        return Arrays.stream(Rol.values()).filter(usuario::puede)
                .map(rol -> new SimpleGrantedAuthority("ROLE_" + rol)).toList();
    }

    private static Optional<UUID> id(HttpServletRequest pedido) {
        return Optional.ofNullable(pedido.getSession(false))
                .map(sesion -> (String) sesion.getAttribute(ID))
                .map(UUID::fromString);
    }
}
