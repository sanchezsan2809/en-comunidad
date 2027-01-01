package ar.encomunidad.web;

import ar.encomunidad.auditoria.CambioDeRecorrido;
import ar.encomunidad.recorridos.Condicion;
import ar.encomunidad.recorridos.ContenidoEscrito.CuidadoEscrito;
import ar.encomunidad.recorridos.ContenidoEscrito.FuenteEscrita;
import ar.encomunidad.recorridos.ContenidoEscrito.PasoEscrito;
import ar.encomunidad.recorridos.ContenidoEscrito;
import ar.encomunidad.recorridos.Cuidado;
import ar.encomunidad.recorridos.Diferencias;
import ar.encomunidad.recorridos.EdicionDeRecorridos.Detalle;
import ar.encomunidad.recorridos.EdicionDeRecorridos.Visto;
import ar.encomunidad.recorridos.Paso;
import ar.encomunidad.recorridos.Recorrido;
import ar.encomunidad.recorridos.Validacion;
import ar.encomunidad.recorridos.VersionDeRecorrido;
import ar.encomunidad.web.FichaDto.FuenteDto;
import ar.encomunidad.web.RecorridoDto.CondicionDto;
import ar.encomunidad.web.RecorridoDto.CuidadoDto;
import ar.encomunidad.web.RecorridoDto.SituacionDto;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/** Una versión de un recorrido para quien lo mantiene. Quien lo consulta recibe un {@link RecorridoDto}. */
@Schema(name = "VersionDeRecorrido")
record VersionDeRecorridoDto(
        UUID id,
        SituacionDto situacion,
        @Schema(nullable = true, description = "Cargo de quien lo validó. null en un borrador") String validadoPor,
        @Schema(nullable = true) LocalDate validado) {

    static VersionDeRecorridoDto de(VersionDeRecorrido v) {
        Recorrido r = v.recorrido();
        return new VersionDeRecorridoDto(v.id(), SituacionDto.de(r), r.validacion().map(Validacion::cargo).orElse(null),
                r.validacion().map(Validacion::fecha).orElse(null));
    }

    @Schema(name = "VersionesDeRecorridos")
    record Lista(@Schema(description = "Por situación y, en cada una, de la más nueva a la más vieja")
            List<VersionDeRecorridoDto> versiones) {
    }

    @Schema(name = "DetalleDeVersion")
    record DetalleDto(
            VersionDeRecorridoDto version,
            @Schema(description = "Se manda al guardar y al publicar, para no pisar lo que hizo otra persona") int edicion,
            FuenteDto fuente,
            List<PasoDeVersionDto> pasos,
            List<CuidadoDto> cuidados,
            @Schema(nullable = true, description = "La que se retira si se publica esta. null si no hay") UUID publicada,
            @Schema(description = "false si no es un borrador, o si ya se publicó una versión más nueva") boolean sePuedePublicar,
            @Schema(description = "De lo más nuevo a lo más viejo. Vacía si vino con la aplicación") List<CambioDto> cambios) {

        static DetalleDto de(Detalle d, Function<UUID, String> correos) {
            Recorrido r = d.version().recorrido();
            return new DetalleDto(VersionDeRecorridoDto.de(d.version()), d.version().edicion(), FuenteDto.de(r.fuente()),
                    r.pasos().stream().map(PasoDeVersionDto::de).toList(), describir(r.cuidados()), d.publicada().orElse(null),
                    d.sePuedePublicar(), d.cambios().stream()
                            .map(c -> new CambioDto(c.fecha(), c.que(), correos.apply(c.usuario()))).toList());
        }
    }

    @Schema(name = "PasoDeVersion")
    record PasoDeVersionDto(
            @Schema(description = "La misma en las versiones que salen de esta") UUID clave,
            int orden,
            String accion,
            @Schema(description = "La impresa en la fuente") int pagina,
            CondicionDto condicion,
            @Schema(description = "null si el paso no pide recurrir a nadie", types = {"object", "null"}) FuncionDto destino,
            List<String> tenerAMano) {

        static PasoDeVersionDto de(Paso p) {
            return new PasoDeVersionDto(p.clave(), p.orden(), p.accion(), p.pagina(), CondicionDto.de(p.condicion()),
                    p.destino().map(FuncionDto::de).orElse(null), p.tenerAMano());
        }
    }

    @Schema(name = "CambioDeRecorrido")
    record CambioDto(Instant fecha, CambioDeRecorrido.Que que, @Schema(description = "Correo de la cuenta") String usuario) {
    }

    @Schema(name = "DiferenciasDeRecorrido")
    record DiferenciasDto(
            @Schema(description = "null si es la misma", types = {"object", "null"}) CambioDeFuenteDto fuente,
            @Schema(description = "Solo los que cambiaron, en el orden de la versión nueva. Los quitados van al final")
            List<CambioDePasoDto> pasos,
            List<CuidadoDto> cuidadosNuevos,
            List<CuidadoDto> cuidadosQuitados) {

        static DiferenciasDto de(Diferencias d) {
            return new DiferenciasDto(
                    d.fuente().map(f -> new CambioDeFuenteDto(FuenteDto.de(f.antes()), FuenteDto.de(f.despues()))).orElse(null),
                    d.pasos().stream().map(p -> new CambioDePasoDto(List.copyOf(p.que()),
                            p.antes().map(PasoDeVersionDto::de).orElse(null),
                            p.despues().map(PasoDeVersionDto::de).orElse(null))).toList(),
                    describir(d.cuidadosNuevos()), describir(d.cuidadosQuitados()));
        }
    }

    @Schema(name = "CambioDeFuente")
    record CambioDeFuenteDto(FuenteDto antes, FuenteDto despues) {
    }

    @Schema(name = "CambioDePaso")
    record CambioDePasoDto(
            @Schema(description = "Un paso se puede cambiar y mover a la vez") List<Diferencias.Que> que,
            @Schema(description = "null si es nuevo", types = {"object", "null"}) PasoDeVersionDto antes,
            @Schema(description = "null si se quitó", types = {"object", "null"}) PasoDeVersionDto despues) {
    }

    @Schema(name = VersionNuevaDto.NOMBRE, requiredProperties = "desde")
    record VersionNuevaDto(@Schema(description = "Id de la versión que se copia, en cualquier estado") UUID desde) {

        static final String NOMBRE = "VersionNuevaDeRecorrido";

        UUID exigirDesde() {
            return exigir(desde, "Falta elegir de qué versión sale.");
        }
    }

    @Schema(name = BorradorDto.NOMBRE, requiredProperties = {"edicion", "fuente", "pasos", "cuidados"})
    record BorradorDto(
            @Schema(description = "La que se abrió para editar") Integer edicion,
            FuenteNuevaDto fuente,
            @Schema(description = "Todos, en su orden") List<PasoNuevoDto> pasos,
            List<CuidadoDto> cuidados) {

        static final String NOMBRE = "BorradorDeRecorrido";

        int exigirEdicion() {
            return exigir(edicion, FALTA_LA_EDICION);
        }

        ContenidoEscrito aContenido() {
            return new ContenidoEscrito(fuente == null ? null : new FuenteEscrita(fuente.nombre, fuente.enlace, fuente.fecha),
                    pasos == null ? null : pasos.stream().map(p -> p == null ? null : p.aPaso()).toList(),
                    cuidados == null ? null : cuidados.stream()
                            .map(c -> c == null ? null : new CuidadoEscrito(c.texto(), c.pagina())).toList());
        }

        /** Spring escribe el cuerpo en el registro si se sube su nivel de detalle. */
        @Override
        public String toString() {
            return NOMBRE;
        }
    }

    @Schema(name = FuenteNuevaDto.NOMBRE, requiredProperties = "nombre")
    record FuenteNuevaDto(String nombre, String enlace, @Schema(description = "AAAA o AAAA-MM-DD") String fecha) {

        static final String NOMBRE = "FuenteDeRecorrido";
    }

    @Schema(name = PasoNuevoDto.NOMBRE, requiredProperties = {"accion", "pagina"})
    record PasoNuevoDto(
            @Schema(description = "Falta si el paso es nuevo") UUID clave,
            String accion,
            Integer pagina,
            CondicionDto condicion,
            @Schema(description = "Código de la función. Falta si no hay que recurrir a nadie") String destino,
            List<String> tenerAMano) {

        static final String NOMBRE = "PasoNuevo";

        PasoEscrito aPaso() {
            return new PasoEscrito(clave, accion, pagina, condicion == null ? null : new Condicion(
                    Optional.ofNullable(condicion.edad()), Optional.ofNullable(condicion.gestion()),
                    Optional.ofNullable(condicion.conEquipoDeOrientacion())), destino, tenerAMano);
        }
    }

    @Schema(name = PublicacionDto.NOMBRE, requiredProperties = {"edicion", "cargo", "fecha", "sinDatosDePersonas"})
    record PublicacionDto(
            @Schema(description = "La que se revisó") Integer edicion,
            @Schema(description = "La versión que se retira. Falta si no había ninguna publicada") UUID publicada,
            @Schema(description = "De quien lo validó. Un cargo, sin nombres") String cargo,
            @Schema(description = "Cuándo lo validó") LocalDate fecha,
            @Schema(description = "Confirma que no hay nombres ni datos de personas: después no se puede cambiar")
            Boolean sinDatosDePersonas) {

        static final String NOMBRE = "PublicacionDeRecorrido";

        Visto visto() {
            return new Visto(exigir(edicion, FALTA_LA_EDICION), Optional.ofNullable(publicada));
        }
    }

    private static final String FALTA_LA_EDICION = "Falta la edición del borrador.";

    private static <T> T exigir(T valor, String siFalta) {
        if (valor == null) {
            throw ErrorDeConsulta.datoInvalido(siFalta);
        }
        return valor;
    }

    private static List<CuidadoDto> describir(List<Cuidado> cuidados) {
        return cuidados.stream().map(c -> new CuidadoDto(c.texto(), c.pagina())).toList();
    }
}
