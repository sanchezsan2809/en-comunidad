package ar.encomunidad.cuentas;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Una cuenta. La clave no está acá: solo la conoce quien la guarda.
 *
 * @param debeCambiarClave si todavía usa la clave temporal. Hasta cambiarla no puede hacer otra cosa
 * @param institucion la que representa, si administración le asignó una
 */
public record Usuario(UUID id, String correo, Rol rol, boolean activo, boolean debeCambiarClave,
        Optional<UUID> institucion) {

    public Usuario {
        Objects.requireNonNull(id);
        Objects.requireNonNull(correo);
        Objects.requireNonNull(rol);
        Objects.requireNonNull(institucion);
    }

    /** Si puede hacer ahora lo que permite ese rol. */
    public boolean puede(Rol necesario) {
        return activo && !debeCambiarClave && rol.incluye(necesario);
    }

    public boolean representaA(UUID otra) {
        return institucion.filter(otra::equals).isPresent();
    }

    public boolean administra() {
        return activo && rol == Rol.ADMINISTRACION;
    }

    public Usuario conRol(Rol nuevo) {
        return new Usuario(id, correo, nuevo, activo, debeCambiarClave, institucion);
    }

    public Usuario conActivo(boolean nuevo) {
        return new Usuario(id, correo, rol, nuevo, debeCambiarClave, institucion);
    }

    public Usuario conInstitucion(Optional<UUID> nueva) {
        return new Usuario(id, correo, rol, activo, debeCambiarClave, nueva);
    }
}
