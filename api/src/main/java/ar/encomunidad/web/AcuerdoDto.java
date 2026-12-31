package ar.encomunidad.web;

import ar.encomunidad.acuerdos.Acuerdo;
import ar.encomunidad.acuerdos.Acuerdo.Situacion;
import ar.encomunidad.acuerdos.Conformidad;
import ar.encomunidad.acuerdos.Constancia;
import ar.encomunidad.acuerdos.Contacto;
import ar.encomunidad.acuerdos.GestionDeAcuerdos;
import ar.encomunidad.acuerdos.GestionDeAcuerdos.Decision;
import ar.encomunidad.acuerdos.GestionDeAcuerdos.Forma;
import ar.encomunidad.acuerdos.GestionDeAcuerdos.Permiso;
import ar.encomunidad.acuerdos.Parte;
import ar.encomunidad.acuerdos.VersionAcuerdo;
import ar.encomunidad.auditoria.CambioDeAcuerdo;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.web.UsuarioDto.Representada;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/** Un acuerdo como lo puede ver quien pregunta: lo pendiente, lo rechazado y las constancias son solo para algunos. */
@Schema(name = "Acuerdo")
record AcuerdoDto(
        UUID id,
        @Schema(description = "Depende del día en que se consulta") Situacion situacion,
        @Schema(description = "Siempre dos") List<ParteDto> partes,
        @Schema(description = "La que aceptaron las dos partes. Puede estar vencida", types = {"object", "null"})
        VersionDto vigente,
        @Schema(description = "La que espera conformidad. null también para quien no puede verla", types = {"object", "null"})
        VersionDto pendiente,
        @Schema(description = "Rechazadas y reemplazadas, de la más nueva a la más vieja. Vacía para quien no puede verlas")
        List<VersionDto> anteriores,
        @Schema(nullable = true) Instant baja,
        @Schema(description = "true si se borraron los textos por tener datos de una persona") boolean borrado,
        @Schema(description = "Si quien consulta ve también el historial") boolean veHistorial,
        @Schema(description = "Si puede proponer un cambio o una renovación") boolean puedeProponer,
        boolean puedeBorrarTextos) {

    @Schema(name = "Acuerdos")
    record Lista(List<AcuerdoDto> acuerdos, @Schema(description = "Si puede cargar uno para esta institución") boolean puedeCargar) {
    }

    @Schema(name = "ParteDeAcuerdo")
    record ParteDto(
            Representada institucion,
            @Schema(description = "null si se borraron los textos", types = {"object", "null"}) ContactoDto contacto,
            @Schema(nullable = true, description = "Cómo puede aceptar en su nombre quien consulta. null si no puede") Forma acepta,
            @Schema(nullable = true, description = "Cómo puede rechazar, cambiar el contacto o dar de baja en su nombre")
            Forma decide) {
    }

    @Schema(name = "ContactoDeAcuerdo")
    record ContactoDto(String cargo, String via) {

        Contacto aContacto() {
            return new Contacto(cargo, via);
        }
    }

    @Schema(name = "VersionDeAcuerdo")
    record VersionDto(
            int numero,
            @Schema(nullable = true, description = "null si se borraron los textos") String proposito,
            @Schema(nullable = true, description = "El último día en que vale. null si no vence") LocalDate vencimiento,
            VersionAcuerdo.Estado estado,
            boolean vencida,
            Instant creada,
            List<ConformidadDto> conformidades) {
    }

    @Schema(name = "ConformidadDeAcuerdo")
    record ConformidadDto(
            UUID institucion,
            @Schema(description = "CUENTA si la confirmó la propia institución, también si ratificó una constancia") Forma forma,
            Instant registrada,
            @Schema(nullable = true) Instant ratificada,
            @Schema(description = "null si no hay, o para quien no puede verla", types = {"object", "null"})
            ConstanciaDto constancia) {
    }

    @Schema(name = "Constancia")
    record ConstanciaDto(
            @Schema(nullable = true, description = "De quien lo decidió. Un cargo, sin nombres. null si se borraron los textos")
            String cargo,
            Constancia.Medio medio,
            @Schema(description = "Cuándo lo decidió") LocalDate fecha) {

        static ConstanciaDto de(Constancia c) {
            return new ConstanciaDto(c.cargo().orElse(null), c.medio(), c.fecha());
        }

        Constancia aConstancia() {
            return Constancia.nueva(cargo, medio, fecha);
        }
    }

    @Schema(name = "HistorialDeAcuerdo")
    record HistorialDto(List<CambioDto> cambios) {
    }

    @Schema(name = "CambioDeAcuerdo")
    record CambioDto(
            UUID id,
            Instant fecha,
            CambioDeAcuerdo.Que que,
            @Schema(nullable = true) Integer version,
            @Schema(nullable = true, description = "En nombre de cuál. null si no fue en nombre de una") UUID institucion,
            @Schema(description = "null si se hizo con una cuenta", types = {"object", "null"}) ConstanciaDto constancia,
            @Schema(nullable = true, description = "Correo de la cuenta. Solo para quienes revisan") String usuario) {
    }

    @Schema(name = AcuerdoNuevoDto.NOMBRE, requiredProperties = {"partes", "proposito", "contactoInstitucional"})
    record AcuerdoNuevoDto(
            @Schema(description = "Las dos") List<ParteNuevaDto> partes,
            String proposito,
            LocalDate vencimiento,
            @Schema(description = "Confirma que los contactos son de las instituciones y no de una persona")
            Boolean contactoInstitucional) {

        static final String NOMBRE = "AcuerdoNuevo";

        List<Parte> aPartes() {
            if (partes == null || partes.size() != 2 || partes.stream().anyMatch(p -> p == null || p.institucion() == null)) {
                throw ErrorDeConsulta.datoInvalido("Faltan las dos instituciones.");
            }
            return partes.stream().map(p -> new Parte(p.institucion(), new Contacto(p.cargo(), p.via()))).toList();
        }
    }

    @Schema(name = "ParteNueva")
    record ParteNuevaDto(UUID institucion, String cargo, String via) {
    }

    @Schema(name = VersionNuevaDto.NOMBRE, requiredProperties = "proposito")
    record VersionNuevaDto(String proposito, LocalDate vencimiento) {

        static final String NOMBRE = "VersionNueva";
    }

    @Schema(name = DecisionDto.NOMBRE, requiredProperties = "institucion")
    record DecisionDto(
            @Schema(description = "En nombre de cuál") UUID institucion,
            @Schema(description = "Falta si se hace con una cuenta de la institución") ConstanciaDto constancia) {

        static final String NOMBRE = "DecisionDeParte";

        Decision aDecision() {
            return decision(institucion, constancia);
        }
    }

    @Schema(name = ContactoNuevoDto.NOMBRE, requiredProperties = {"cargo", "via", "contactoInstitucional"})
    record ContactoNuevoDto(
            String cargo,
            String via,
            Boolean contactoInstitucional,
            @Schema(description = "Falta si se hace con una cuenta de la institución") ConstanciaDto constancia) {

        static final String NOMBRE = "ContactoNuevo";
    }

    static Decision decision(UUID institucion, ConstanciaDto constancia) {
        if (institucion == null) {
            throw ErrorDeConsulta.datoInvalido("Falta en nombre de qué institución.");
        }
        return new Decision(institucion, Optional.ofNullable(constancia).map(ConstanciaDto::aConstancia));
    }

    /** @param nombres nombre de una institución por su id */
    static AcuerdoDto de(Acuerdo a, GestionDeAcuerdos gestion, Usuario quien, Function<UUID, String> nombres) {
        LocalDate hoy = gestion.hoy();
        boolean todo = gestion.veTodo(a, quien);
        Function<VersionAcuerdo, VersionDto> version = v -> new VersionDto(v.numero(), v.proposito().orElse(null),
                v.vencimiento().orElse(null), v.estado(), v.vencida(hoy), v.creada(),
                v.conformidades().stream().map(c -> conformidad(a, c, todo)).toList());
        List<ParteDto> partes = a.partes().stream().map(p -> {
            Permiso permiso = gestion.permiso(a, p.institucion(), quien);
            return new ParteDto(new Representada(p.institucion().toString(), nombres.apply(p.institucion())),
                    p.contacto().map(c -> new ContactoDto(c.cargo(), c.via())).orElse(null),
                    permiso.acepta().orElse(null), permiso.decide().orElse(null));
        }).toList();
        List<VersionDto> anteriores = !todo ? List.of() : a.versiones().stream()
                .filter(v -> v.estado() == VersionAcuerdo.Estado.RECHAZADA || v.estado() == VersionAcuerdo.Estado.REEMPLAZADA)
                .sorted(Comparator.comparingInt(VersionAcuerdo::numero).reversed()).map(version).toList();
        return new AcuerdoDto(a.id(), a.situacion(hoy), partes, a.vigente().map(version).orElse(null),
                a.pendiente().filter(v -> todo).map(version).orElse(null), anteriores, a.baja().orElse(null), a.borrado(), todo,
                gestion.puedeProponer(a, quien), gestion.puedeBorrarTextos(a, quien));
    }

    private static ConformidadDto conformidad(Acuerdo a, Conformidad c, boolean todo) {
        return new ConformidadDto(c.institucion(), c.porLaInstitucion() ? Forma.CUENTA : Forma.CONSTANCIA,
                c.registrada().cuando(), c.ratificacion().map(Conformidad.Firma::cuando).orElse(null),
                c.constancia().filter(id -> todo).flatMap(a::constancia).map(ConstanciaDto::de).orElse(null));
    }
}
