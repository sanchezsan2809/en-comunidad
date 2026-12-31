package ar.encomunidad.acuerdos;

import ar.encomunidad.acuerdos.Conformidad.Firma;
import ar.encomunidad.acuerdos.VersionAcuerdo.Estado;
import ar.encomunidad.auditoria.CambioDeAcuerdo;
import ar.encomunidad.auditoria.CambioDeAcuerdo.Que;
import ar.encomunidad.auditoria.HistorialDeAcuerdos;
import ar.encomunidad.cuentas.Cuentas;
import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Directorio;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Quién puede hacer qué con un acuerdo. Deciden las partes: con una cuenta que las representa o, si no, con una constancia
 * que registra quien revisa. Cada cambio y su registro ocurren en una sola transacción.
 */
public final class GestionDeAcuerdos {

    private final Acuerdos acuerdos;
    private final Directorio directorio;
    private final Cuentas cuentas;
    private final HistorialDeAcuerdos historial;
    private final Transaccion transaccion;
    private final Clock reloj;

    /** @param reloj con la zona horaria de Pilar, para saber qué día es */
    public GestionDeAcuerdos(Acuerdos acuerdos, Directorio directorio, Cuentas cuentas, HistorialDeAcuerdos historial,
            Transaccion transaccion, Clock reloj) {
        this.acuerdos = acuerdos;
        this.directorio = directorio;
        this.cuentas = cuentas;
        this.historial = historial;
        this.transaccion = transaccion;
        this.reloj = reloj;
    }

    /** En nombre de quién se actúa, y con qué respaldo. Sin constancia, con la propia cuenta. */
    public record Decision(UUID institucion, Optional<Constancia> constancia) {
    }

    /** Cómo puede actuar una cuenta en nombre de una parte. */
    public enum Forma { CUENTA, CONSTANCIA }

    /**
     * @param acepta si puede aceptar o ratificar la versión que corresponde, y cómo
     * @param decide si puede rechazar, cambiar el contacto y dar de baja, y cómo
     */
    public record Permiso(Optional<Forma> acepta, Optional<Forma> decide) {
    }

    /** @param cambios del más nuevo al más viejo. Sus constancias están en el acuerdo */
    public record Registro(Acuerdo acuerdo, List<CambioDeAcuerdo> cambios) {
    }

    public LocalDate hoy() {
        return LocalDate.now(reloj);
    }

    /** Los que esa cuenta puede ver. */
    public List<Acuerdo> de(UUID institucion, Usuario quien) {
        return acuerdos.de(institucion).stream().filter(a -> loVe(a, quien)).toList();
    }

    /** Si ve también lo pendiente, lo rechazado, lo reemplazado y el historial. */
    public boolean veTodo(Acuerdo acuerdo, Usuario quien) {
        return quien.puede(Rol.REVISION) || quien.puede(Rol.CONSULTA) && representaAlguna(acuerdo, quien);
    }

    /** Lo que valió alguna vez lo ve cualquier cuenta. */
    private boolean loVe(Acuerdo acuerdo, Usuario quien) {
        return quien.puede(Rol.CONSULTA) && (acuerdo.vigente().isPresent() || veTodo(acuerdo, quien));
    }

    public Registro historial(UUID id, Usuario quien) {
        Acuerdo acuerdo = visible(acuerdos.porId(id), quien);
        if (!veTodo(acuerdo, quien)) {
            throw AcuerdoRechazado.sinPermiso("El historial lo ven las dos instituciones y quienes revisan.");
        }
        return new Registro(acuerdo, historial.de(id));
    }

    /**
     * Si carga alguien de una de las partes, eso ya es la conformidad de su institución. Si carga quien revisa, de ninguna.
     *
     * @param institucional si confirmó que los contactos son de las instituciones (ADR 14)
     */
    public Acuerdo cargar(Usuario quien, Parte una, Parte otra, String proposito, Optional<LocalDate> vencimiento,
            boolean institucional) {
        Firma firma = firma(quien);
        Acuerdo nuevo = Acuerdo.nuevo(una, otra, proposito, vencimiento, firma, hoy());
        exigirQuePuedaProponer(nuevo, quien);
        exigirInstitucional(institucional);
        for (Parte parte : nuevo.partes()) {
            if (directorio.porId(parte.institucion().toString()).isEmpty()) {
                throw AcuerdoRechazado.invalido("Las dos instituciones tienen que estar en el directorio.");
            }
        }
        Acuerdo cargado = conLaPropia(nuevo, 1, quien, firma);
        return transaccion.ejecutar(() -> {
            acuerdos.agregar(cargado);
            historial.registrar(cambio(cargado, Que.CARGA, Optional.of(1), Optional.empty(), Optional.empty(), quien, firma));
            registrarLaPropia(cargado, 1, quien, firma);
            return cargado;
        });
    }

    /** Un cambio de propósito, de vencimiento o una renovación: siempre es otra versión. */
    public Acuerdo proponer(UUID id, Usuario quien, String proposito, Optional<LocalDate> vencimiento) {
        return transaccion.ejecutar(() -> {
            Acuerdo acuerdo = visible(acuerdos.paraCambiar(id), quien);
            exigirQuePuedaProponer(acuerdo, quien);
            Firma firma = firma(quien);
            Acuerdo con = acuerdo.proponer(proposito, vencimiento, firma, hoy());
            int numero = con.versiones().getLast().numero();
            Acuerdo propuesto = conLaPropia(con, numero, quien, firma);
            acuerdos.actualizar(propuesto);
            historial.registrar(cambio(propuesto, Que.VERSION, Optional.of(numero), Optional.empty(), Optional.empty(), quien, firma));
            registrarLaPropia(propuesto, numero, quien, firma);
            return propuesto;
        });
    }

    public Acuerdo aceptar(UUID id, int numero, Usuario quien, Decision decision) {
        return transaccion.ejecutar(() -> {
            Acuerdo acuerdo = paraDecidir(id, quien, decision, false);
            Firma firma = firma(quien);
            boolean ratifica = Acuerdo.ratifica(acuerdo.version(numero), decision.institucion(), decision.constancia().isEmpty());
            return guardar(acuerdo.aceptar(numero, decision.institucion(), decision.constancia(), firma, hoy()),
                    ratifica ? Que.RATIFICACION : Que.CONFORMIDAD, Optional.of(numero), decision, quien, firma);
        });
    }

    public Acuerdo rechazar(UUID id, int numero, Usuario quien, Decision decision) {
        return transaccion.ejecutar(() -> guardar(paraDecidir(id, quien, decision, true).rechazar(numero, decision.constancia()),
                Que.RECHAZO, Optional.of(numero), decision, quien, firma(quien)));
    }

    /** No pide conformidad: la otra parte lo ve en el historial, sin lo que decía antes. */
    public Acuerdo cambiarContacto(UUID id, Usuario quien, Decision decision, Contacto contacto, boolean institucional) {
        return transaccion.ejecutar(() -> {
            Acuerdo acuerdo = paraDecidir(id, quien, decision, true);
            exigirInstitucional(institucional);
            return guardar(acuerdo.cambiarContacto(decision.institucion(), contacto, decision.constancia()),
                    Que.CONTACTO, Optional.empty(), decision, quien, firma(quien));
        });
    }

    public Acuerdo darDeBaja(UUID id, Usuario quien, Decision decision) {
        return transaccion.ejecutar(() -> {
            Firma firma = firma(quien);
            return guardar(paraDecidir(id, quien, decision, true).darDeBaja(decision.constancia(), firma.cuando()),
                    Que.BAJA, Optional.empty(), decision, quien, firma);
        });
    }

    /** Si se cargaron datos de una persona. */
    public Acuerdo borrarTextos(UUID id, Usuario quien) {
        return transaccion.ejecutar(() -> {
            Acuerdo acuerdo = visible(acuerdos.paraCambiar(id), quien);
            if (!quien.puede(Rol.REVISION)) {
                throw AcuerdoRechazado.sinPermiso("Los textos los borra quien revisa.");
            }
            Firma firma = firma(quien);
            Acuerdo borrado = acuerdo.borrarTextos(firma.cuando());
            acuerdos.actualizar(borrado);
            historial.registrar(cambio(borrado, Que.BORRADO, Optional.empty(), Optional.empty(), Optional.empty(), quien, firma));
            return borrado;
        });
    }

    /** Lo que esa cuenta puede hacer en nombre de una de las partes. Las mismas reglas que se aplican al hacerlo. */
    public Permiso permiso(Acuerdo acuerdo, UUID institucion, Usuario quien) {
        if (acuerdo.baja().isPresent()) {
            return new Permiso(Optional.empty(), Optional.empty());
        }
        Optional<Forma> forma = forma(acuerdo, institucion, quien);
        // Se puede ratificar la vigente. Si hay una pendiente, primero esa.
        boolean falta = acuerdo.pendiente().or(acuerdo::vigente).filter(v -> !v.vencida(hoy()))
                .filter(v -> v.estado() == Estado.PENDIENTE && v.conformidadDe(institucion).isEmpty()
                        || Acuerdo.ratifica(v, institucion, forma.filter(f -> f == Forma.CUENTA).isPresent()))
                .isPresent();
        return new Permiso(forma.filter(f -> falta), forma.filter(f -> f == Forma.CUENTA || !tieneCuenta(institucion)));
    }

    public boolean puedeProponer(Acuerdo acuerdo, Usuario quien) {
        return acuerdo.baja().isEmpty() && acuerdo.pendiente().isEmpty() && puedeCargar(acuerdo, quien);
    }

    public boolean puedeBorrarTextos(Acuerdo acuerdo, Usuario quien) {
        return !acuerdo.borrado() && quien.puede(Rol.REVISION);
    }

    /** Vacío si no puede. Quien representa a una parte nunca deja constancia, tampoco de la otra. */
    private static Optional<Forma> forma(Acuerdo acuerdo, UUID institucion, Usuario quien) {
        if (!quien.puede(Rol.CONSULTA) || !acuerdo.esParte(institucion)) {
            return Optional.empty();
        }
        if (quien.representaA(institucion)) {
            return Optional.of(Forma.CUENTA);
        }
        return quien.puede(Rol.REVISION) && !representaAlguna(acuerdo, quien) ? Optional.of(Forma.CONSTANCIA) : Optional.empty();
    }

    private Acuerdo paraDecidir(UUID id, Usuario quien, Decision decision, boolean soloSinCuenta) {
        Acuerdo acuerdo = visible(acuerdos.paraCambiar(id), quien);
        Forma pedida = decision.constancia().isPresent() ? Forma.CONSTANCIA : Forma.CUENTA;
        if (forma(acuerdo, decision.institucion(), quien).filter(f -> f == pedida).isEmpty()) {
            throw AcuerdoRechazado.sinPermiso(pedida == Forma.CONSTANCIA
                    ? "Una constancia la registra quien revisa y no representa a ninguna de las dos instituciones."
                    : "Eso lo decide una cuenta que represente a la institución.");
        }
        if (pedida == Forma.CONSTANCIA && soloSinCuenta && tieneCuenta(decision.institucion())) {
            throw AcuerdoRechazado.sinPermiso("Esa institución tiene una cuenta: lo tiene que hacer con ella.");
        }
        if (decision.constancia().filter(c -> c.fecha().isAfter(hoy())).isPresent()) {
            throw AcuerdoRechazado.invalido("La fecha de la constancia todavía no llegó.");
        }
        return acuerdo;
    }

    private boolean tieneCuenta(UUID institucion) {
        return cuentas.todas().stream().anyMatch(u -> u.activo() && u.representaA(institucion));
    }

    private Acuerdo visible(Optional<Acuerdo> acuerdo, Usuario quien) {
        return acuerdo.filter(a -> loVe(a, quien)).orElseThrow(AcuerdoRechazado::inexistente);
    }

    private static boolean representaAlguna(Acuerdo acuerdo, Usuario quien) {
        return quien.institucion().filter(acuerdo::esParte).isPresent();
    }

    private static boolean puedeCargar(Acuerdo acuerdo, Usuario quien) {
        return quien.puede(Rol.REVISION) || quien.puede(Rol.CONSULTA) && representaAlguna(acuerdo, quien);
    }

    private static void exigirQuePuedaProponer(Acuerdo acuerdo, Usuario quien) {
        if (!puedeCargar(acuerdo, quien)) {
            throw AcuerdoRechazado.sinPermiso("Lo puede hacer una cuenta de alguna de las dos instituciones, o quien revisa.");
        }
    }

    private static void exigirInstitucional(boolean confirmado) {
        if (!confirmado) {
            throw AcuerdoRechazado.invalido("Falta confirmar que el contacto es de la institución y no de una persona.");
        }
    }

    private Acuerdo conLaPropia(Acuerdo acuerdo, int numero, Usuario quien, Firma firma) {
        return quien.institucion().filter(acuerdo::esParte)
                .map(propia -> acuerdo.aceptar(numero, propia, Optional.empty(), firma, hoy())).orElse(acuerdo);
    }

    private void registrarLaPropia(Acuerdo acuerdo, int numero, Usuario quien, Firma firma) {
        quien.institucion().filter(acuerdo::esParte).ifPresent(propia -> historial.registrar(
                cambio(acuerdo, Que.CONFORMIDAD, Optional.of(numero), Optional.of(propia), Optional.empty(), quien, firma)));
    }

    private Acuerdo guardar(Acuerdo cambiado, Que que, Optional<Integer> version, Decision decision, Usuario quien, Firma firma) {
        acuerdos.actualizar(cambiado);
        historial.registrar(cambio(cambiado, que, version, Optional.of(decision.institucion()),
                decision.constancia().map(Constancia::id), quien, firma));
        return cambiado;
    }

    private static CambioDeAcuerdo cambio(Acuerdo acuerdo, Que que, Optional<Integer> version, Optional<UUID> institucion,
            Optional<UUID> constancia, Usuario quien, Firma firma) {
        return new CambioDeAcuerdo(UUID.randomUUID(), acuerdo.id(), que, version, institucion, constancia, quien.id(),
                quien.rol(), firma.cuando());
    }

    /** PostgreSQL guarda microsegundos. */
    private Firma firma(Usuario quien) {
        Instant ahora = reloj.instant().truncatedTo(ChronoUnit.MICROS);
        return new Firma(quien.id(), ahora);
    }
}
