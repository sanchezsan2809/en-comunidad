package ar.encomunidad.cuentas;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Las cuentas y sus reglas. Lo que no se puede hacer termina en {@link CuentaRechazada}. */
public interface Cuentas {

    /** @param claveTemporal solo si se generó una. No se guarda: es la única vez que se puede ver */
    record Resultado(Usuario usuario, Optional<String> claveTemporal) {
    }

    /** Por correo. */
    List<Usuario> todas();

    Optional<Usuario> porId(UUID id);

    /** Vacío si el correo no existe, la clave no coincide o la cuenta está desactivada, sin decir cuál. */
    Optional<Usuario> ingresar(String correo, String clave);

    /** Crea una cuenta con una clave temporal. */
    Resultado crear(String correo, Rol rol, Optional<UUID> institucion);

    /** Si cambian el rol, el estado o la clave, cierra las sesiones de la cuenta. */
    Resultado modificar(UUID id, UnaryOperator<Usuario> cambio, boolean generarClave);

    /**
     * Cierra las demás sesiones de la cuenta.
     *
     * @param sesion la que se conserva
     */
    Usuario cambiarClave(UUID id, String actual, String nueva, String sesion);
}
