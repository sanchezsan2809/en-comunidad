package ar.encomunidad.web;

import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import java.util.function.Function;

@Schema(name = "Usuario")
record UsuarioDto(
        UUID id,
        String correo,
        @Schema(description = "Cada rol puede lo de los anteriores") Rol rol,
        boolean activo,
        @Schema(description = "true si todavía usa la clave temporal. Hasta cambiarla no puede hacer otra cosa")
        boolean debeCambiarClave,
        @Schema(description = "La que representa, si administración le asignó una", types = {"object", "null"})
        Representada institucion) {

    @Schema(name = "InstitucionRepresentada")
    record Representada(String id, String nombre) {
    }

    /** @param nombres nombre de una institución por su id */
    static UsuarioDto de(Usuario u, Function<String, String> nombres) {
        return new UsuarioDto(u.id(), u.correo(), u.rol(), u.activo(), u.debeCambiarClave(),
                u.institucion().map(UUID::toString).map(id -> new Representada(id, nombres.apply(id))).orElse(null));
    }
}
