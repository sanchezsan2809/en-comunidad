package ar.encomunidad.web;

import static java.util.stream.Collectors.toMap;

import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.web.CuentasDto.CambioDeCuentaDto;
import ar.encomunidad.web.CuentasDto.CuentaConClaveDto;
import ar.encomunidad.web.CuentasDto.CuentaNuevaDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Solo para administración (ver {@link Seguridad}). */
@RestController
@RequestMapping(path = "/api/v1/usuarios", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Cuentas")
class UsuariosController {

    private final Cuentas cuentas;
    private final Directorio directorio;

    UsuariosController(Cuentas cuentas, Directorio directorio) {
        this.cuentas = cuentas;
        this.directorio = directorio;
    }

    @GetMapping
    @Operation(summary = "Todas las cuentas, por correo")
    CuentasDto listar() {
        List<Usuario> usuarios = cuentas.todas();
        Map<String, String> nombres = usuarios.stream().allMatch(u -> u.institucion().isEmpty()) ? Map.of()
                : directorio.fichas().stream().map(Ficha::institucion).collect(toMap(Institucion::id, Institucion::nombre));
        return new CuentasDto(usuarios.stream().map(u -> UsuarioDto.de(u, nombres::get)).toList());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear una cuenta", description = "Genera una clave temporal, que se devuelve esta única vez.")
    CuentaConClaveDto crear(@RequestBody CuentaNuevaDto nueva) {
        if (nueva.rol() == null) {
            throw ErrorDeConsulta.datoInvalido("Elegí un rol para la cuenta.");
        }
        Optional<UUID> institucion = Optional.ofNullable(nueva.institucion());
        comprobar(institucion);
        return describir(cuentas.crear(nueva.correo(), nueva.rol(), institucion));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Cambiar el rol, la institución o el estado, o generar otra clave",
            description = "Cambia solo lo que se manda. Si cambian el rol, el estado o la clave, cierra las sesiones de la cuenta.")
    CuentaConClaveDto modificar(@PathVariable UUID id, @RequestBody CambioDeCuentaDto cambio) {
        comprobar(cambio.institucion());
        return describir(cuentas.modificar(id, cambio::aplicar, cambio.generarClave()));
    }

    private void comprobar(Optional<UUID> institucion) {
        if (institucion.isPresent() && directorio.porId(institucion.get().toString()).isEmpty()) {
            throw ErrorDeConsulta.datoInvalido("La institución elegida no está en el directorio.");
        }
    }

    private CuentaConClaveDto describir(Cuentas.Resultado resultado) {
        return new CuentaConClaveDto(UsuarioDto.de(resultado.usuario(),
                id -> directorio.porId(id).map(f -> f.institucion().nombre()).orElseThrow()),
                resultado.claveTemporal().orElse(null));
    }
}
