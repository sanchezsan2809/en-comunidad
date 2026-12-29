package ar.encomunidad.web;

import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Schema(name = "Cuentas")
record CuentasDto(List<UsuarioDto> usuarios) {

    @Schema(name = "CuentaNueva")
    record CuentaNuevaDto(
            String correo,
            Rol rol,
            @Schema(description = "La que va a representar", types = {"string", "null"}) UUID institucion) {
    }

    @Schema(name = "CuentaConClave")
    record CuentaConClaveDto(
            UsuarioDto usuario,
            @Schema(description = "Solo si se generó una. No se vuelve a mostrar", types = {"string", "null"})
            String claveTemporal) {
    }

    /** Lo que no viene no cambia. No es un record porque quitar la institución es mandarla en null. */
    @Schema(name = CambioDeCuentaDto.NOMBRE)
    static final class CambioDeCuentaDto {

        static final String NOMBRE = "CambioDeCuenta";

        private Rol rol;
        private Boolean activo;
        private boolean generarClave;
        private Optional<UUID> institucion;

        public void setRol(Rol rol) {
            this.rol = rol;
        }

        public void setActivo(Boolean activo) {
            this.activo = activo;
        }

        @Schema(description = "true para reemplazar la clave por una temporal")
        public void setGenerarClave(boolean generarClave) {
            this.generarClave = generarClave;
        }

        @Schema(description = "null para quitarla", types = {"string", "null"}, format = "uuid")
        public void setInstitucion(UUID institucion) {
            this.institucion = Optional.ofNullable(institucion);
        }

        boolean generarClave() {
            return generarClave;
        }

        /** La institución que se quiere asignar, si se quiere asignar una. */
        Optional<UUID> institucion() {
            return institucion == null ? Optional.empty() : institucion;
        }

        Usuario aplicar(Usuario usuario) {
            Usuario nuevo = usuario;
            nuevo = rol == null ? nuevo : nuevo.conRol(rol);
            nuevo = activo == null ? nuevo : nuevo.conActivo(activo);
            return institucion == null ? nuevo : nuevo.conInstitucion(institucion);
        }
    }
}
