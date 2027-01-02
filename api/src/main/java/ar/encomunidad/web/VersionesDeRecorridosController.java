package ar.encomunidad.web;

import static java.util.stream.Collectors.toMap;

import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.recorridos.EdicionDeRecorridos;
import ar.encomunidad.recorridos.VersionDeRecorrido;
import ar.encomunidad.web.VersionDeRecorridoDto.BorradorDto;
import ar.encomunidad.web.VersionDeRecorridoDto.DetalleDto;
import ar.encomunidad.web.VersionDeRecorridoDto.DiferenciasDto;
import ar.encomunidad.web.VersionDeRecorridoDto.PublicacionDto;
import ar.encomunidad.web.VersionDeRecorridoDto.VersionNuevaDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Solo administración (ver {@link Seguridad}). Las direcciones llevan el id de la versión y nunca la situación (ADR 12). */
@RestController
@RequestMapping(path = "/api/v1/recorridos/versiones", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Versiones de los recorridos")
class VersionesDeRecorridosController {

    private final EdicionDeRecorridos edicion;
    private final Cuentas cuentas;

    VersionesDeRecorridosController(EdicionDeRecorridos edicion, Cuentas cuentas) {
        this.edicion = edicion;
        this.cuentas = cuentas;
    }

    @GetMapping
    @Operation(summary = "Todas las versiones, en cualquier estado")
    VersionDeRecorridoDto.Lista todas() {
        return new VersionDeRecorridoDto.Lista(edicion.todas().stream()
                .sorted(Comparator.comparingInt((VersionDeRecorrido v) -> v.recorrido().version()).reversed())
                .map(VersionDeRecorridoDto::de).sorted(OrdenAlfabetico.por(v -> v.situacion().nombre())).toList());
    }

    @GetMapping("/{id}")
    @Operation(summary = "El contenido completo de una versión, y quién la creó, la publicó o la retiró")
    DetalleDto detalle(@PathVariable UUID id) {
        return describir(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear un borrador a partir de otra versión")
    DetalleDto crear(@RequestBody VersionNuevaDto nueva, @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(edicion.crear(nueva.exigirDesde(), usuario).id());
    }

    @PutMapping("/{id}")
    @Operation(summary = "Guardar un borrador entero", description = """
            Reemplaza todo el contenido. El orden de los pasos es el de la lista. Responde 409 edicion-vencida si otra persona \
            lo guardó después de abrirlo, y 409 no-es-borrador si ya se publicó.""")
    DetalleDto guardar(@PathVariable UUID id, @RequestBody BorradorDto borrador) {
        return describir(edicion.guardar(id, borrador.exigirEdicion(), borrador.aContenido()).id());
    }

    @PostMapping("/{id}/publicacion")
    @Operation(summary = "Publicar un borrador", description = """
            Lo ve cualquiera, sin cuenta, y retira la versión anterior. Responde 409 si cambió el borrador (edicion-vencida) o la \
            versión publicada (publicacion-vencida), o si ya se publicó una más nueva (borrador-anterior).""")
    DetalleDto publicar(@PathVariable UUID id, @RequestBody PublicacionDto p,
            @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(edicion.publicar(id, p.visto(), p.cargo(), p.fecha(), Boolean.TRUE.equals(p.sinDatosDePersonas()),
                usuario).id());
    }

    @PostMapping("/{id}/retiro")
    @Operation(summary = "Retirar la versión publicada", description = "La situación queda sin recorrido público. Es final.")
    DetalleDto retirar(@PathVariable UUID id, @Parameter(hidden = true) @AuthenticationPrincipal Usuario usuario) {
        return describir(edicion.retirar(id, usuario).id());
    }

    @GetMapping("/{id}/diferencias")
    @Operation(summary = "Qué cambió desde otra versión de la misma situación")
    DiferenciasDto diferencias(@PathVariable UUID id,
            @Parameter(description = "Id de la versión con la que se compara, que se toma como la anterior") @RequestParam UUID con) {
        return DiferenciasDto.de(edicion.diferencias(con, id));
    }

    private DetalleDto describir(UUID id) {
        Map<UUID, String> correos = cuentas.todas().stream().collect(toMap(Usuario::id, Usuario::correo));
        return DetalleDto.de(edicion.detalle(id), correos::get);
    }
}
