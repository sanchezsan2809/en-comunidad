package ar.encomunidad.web;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "Sesion")
record SesionDto(@Schema(description = "null si nadie ingresó", types = {"object", "null"}) UsuarioDto usuario) {

    @Schema(name = "Ingreso")
    record IngresoDto(String correo, String clave) {
    }

    @Schema(name = "CambioDeClave")
    record CambioDeClaveDto(String actual, String nueva) {
    }
}
