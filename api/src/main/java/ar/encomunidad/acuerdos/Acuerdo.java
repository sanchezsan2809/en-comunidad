package ar.encomunidad.acuerdos;

import ar.encomunidad.acuerdos.AcuerdoRechazado.Motivo;
import ar.encomunidad.acuerdos.Conformidad.Firma;
import ar.encomunidad.acuerdos.VersionAcuerdo.Estado;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/**
 * Dos instituciones que trabajan juntas (RF-35). Vale lo que aceptaron las dos, y no cuenta un caso ni la situación que le
 * dio origen. Cada cambio devuelve otro acuerdo; quién puede hacerlo lo decide {@link GestionDeAcuerdos}.
 *
 * @param partes      siempre dos, distintas
 * @param versiones   por número. Como máximo una pendiente y una vigente
 * @param constancias todas las que se registraron, también las de un rechazo, un contacto o una baja
 * @param baja        cuándo se dio de baja. Es final
 * @param borrado     si se borraron los textos porque tenían datos de una persona
 */
public record Acuerdo(UUID id, List<Parte> partes, List<VersionAcuerdo> versiones, List<Constancia> constancias,
        Optional<Instant> baja, boolean borrado) {

    /** Con cuánta anticipación se avisa que vence. */
    public static final int DIAS_DE_AVISO = 60;

    /** Cómo está el acuerdo un día. No se guarda. */
    public enum Situacion {
        /** Todavía no lo aceptaron las dos partes. */
        EN_CONFIRMACION,
        /** Se rechazó y nunca llegó a valer. */
        RECHAZADO,
        VIGENTE,
        POR_VENCER,
        VENCIDO,
        DE_BAJA
    }

    public Acuerdo {
        Objects.requireNonNull(id);
        partes = List.copyOf(partes);
        versiones = List.copyOf(versiones);
        constancias = List.copyOf(constancias);
        Objects.requireNonNull(baja);
        if (partes.size() != 2) {
            throw new IllegalArgumentException("un acuerdo es entre dos instituciones");
        }
        if (partes.get(0).institucion().equals(partes.get(1).institucion())) {
            throw AcuerdoRechazado.invalido("Una institución no puede acordar consigo misma.");
        }
        if (versiones.isEmpty() || cuantas(versiones, Estado.PENDIENTE) > 1 || cuantas(versiones, Estado.VIGENTE) > 1) {
            throw new IllegalArgumentException("como máximo una versión pendiente y una vigente");
        }
    }

    private static long cuantas(List<VersionAcuerdo> versiones, Estado estado) {
        return versiones.stream().filter(v -> v.estado() == estado).count();
    }

    static Acuerdo nuevo(Parte una, Parte otra, String proposito, Optional<LocalDate> vencimiento, Firma firma, LocalDate hoy) {
        return new Acuerdo(UUID.randomUUID(), List.of(una, otra), List.of(version(1, proposito, vencimiento, firma, hoy)),
                List.of(), Optional.empty(), false);
    }

    private static VersionAcuerdo version(int numero, String proposito, Optional<LocalDate> vencimiento, Firma firma,
            LocalDate hoy) {
        VersionAcuerdo nueva = new VersionAcuerdo(numero, Optional.of(proposito == null ? "" : proposito), vencimiento,
                Estado.PENDIENTE, firma.usuario(), firma.cuando(), List.of());
        if (nueva.vencida(hoy)) {
            throw AcuerdoRechazado.invalido("El vencimiento ya pasó.");
        }
        return nueva;
    }

    public Optional<VersionAcuerdo> vigente() {
        return en(Estado.VIGENTE);
    }

    public Optional<VersionAcuerdo> pendiente() {
        return en(Estado.PENDIENTE);
    }

    private Optional<VersionAcuerdo> en(Estado estado) {
        return versiones.stream().filter(v -> v.estado() == estado).findFirst();
    }

    public VersionAcuerdo version(int numero) {
        return versiones.stream().filter(v -> v.numero() == numero).findFirst().orElseThrow(AcuerdoRechazado::inexistente);
    }

    public Optional<Constancia> constancia(UUID cual) {
        return constancias.stream().filter(c -> c.id().equals(cual)).findFirst();
    }

    public boolean esParte(UUID institucion) {
        return partes.stream().anyMatch(p -> p.institucion().equals(institucion));
    }

    public Situacion situacion(LocalDate hoy) {
        if (baja.isPresent()) {
            return Situacion.DE_BAJA;
        }
        return vigente().map(v -> v.vencida(hoy) ? Situacion.VENCIDO
                        : v.vencimiento().filter(dia -> !dia.isAfter(hoy.plusDays(DIAS_DE_AVISO))).isPresent()
                                ? Situacion.POR_VENCER : Situacion.VIGENTE)
                .orElseGet(() -> pendiente().isPresent() ? Situacion.EN_CONFIRMACION : Situacion.RECHAZADO);
    }

    /** La versión vigente no cambia hasta que las dos partes acepten la nueva. */
    Acuerdo proponer(String proposito, Optional<LocalDate> vencimiento, Firma firma, LocalDate hoy) {
        exigirActivo();
        if (pendiente().isPresent()) {
            throw new AcuerdoRechazado(Motivo.VERSION_ABIERTA,
                    "Ya hay un cambio esperando conformidad. Para proponer otro, primero hay que rechazarlo.");
        }
        VersionAcuerdo nueva = version(versiones.getLast().numero() + 1, proposito, vencimiento, firma, hoy);
        if (vigente().filter(v -> v.proposito().equals(nueva.proposito()) && v.vencimiento().equals(vencimiento)).isPresent()) {
            throw AcuerdoRechazado.invalido("El acuerdo ya dice eso: cambiá el propósito o el vencimiento.");
        }
        return conVersiones(Stream.concat(versiones.stream(), Stream.of(nueva)).toList());
    }

    /**
     * Con la segunda conformidad la versión pasa a valer y reemplaza a la anterior. Si la parte ya había aceptado por
     * constancia, su cuenta la ratifica.
     */
    Acuerdo aceptar(int numero, UUID institucion, Optional<Constancia> constancia, Firma firma, LocalDate hoy) {
        exigirActivo();
        VersionAcuerdo version = version(numero);
        Optional<Conformidad> previa = version.conformidadDe(institucion);
        boolean ratifica = ratifica(version, institucion, constancia.isEmpty());
        if (version.estado() != Estado.PENDIENTE && !(ratifica && version.estado() == Estado.VIGENTE)) {
            throw resuelta();
        }
        if (version.vencida(hoy)) {
            throw new AcuerdoRechazado(Motivo.VERSION_VENCIDA, "El vencimiento de esta versión ya pasó: hay que proponer otra.");
        }
        if (previa.isPresent() && !ratifica) {
            throw new AcuerdoRechazado(Motivo.CONFORMIDAD_REPETIDA, "Esa institución ya aceptó esta versión.");
        }
        Conformidad propia = previa.map(p -> p.ratificar(firma))
                .orElseGet(() -> new Conformidad(institucion, constancia.map(Constancia::id), firma, Optional.empty()));
        List<Conformidad> todas = new ArrayList<>(version.conformidades());
        previa.ifPresent(todas::remove);
        todas.add(propia);
        VersionAcuerdo aceptada = version.con(todas);
        if (version.estado() == Estado.VIGENTE || todas.size() < partes.size()) {
            return registrar(constancia).cambiar(numero, v -> aceptada);
        }
        return registrar(constancia).conVersiones(versiones.stream()
                .map(v -> v.numero() == numero ? aceptada.en(Estado.VIGENTE)
                        : v.estado() == Estado.VIGENTE ? v.en(Estado.REEMPLAZADA) : v)
                .toList());
    }

    /** Si aceptar con una cuenta sería ratificar lo que ya había aceptado por constancia. */
    static boolean ratifica(VersionAcuerdo version, UUID institucion, boolean conCuenta) {
        return conCuenta && version.conformidadDe(institucion).filter(c -> !c.porLaInstitucion()).isPresent();
    }

    /** También una vencida: si no, no se podría proponer otra. */
    Acuerdo rechazar(int numero, Optional<Constancia> constancia) {
        exigirActivo();
        if (version(numero).estado() != Estado.PENDIENTE) {
            throw resuelta();
        }
        return registrar(constancia).cambiar(numero, v -> v.en(Estado.RECHAZADA));
    }

    Acuerdo cambiarContacto(UUID institucion, Contacto contacto, Optional<Constancia> constancia) {
        exigirActivo();
        Acuerdo con = registrar(constancia);
        return new Acuerdo(id, partes.stream().map(p -> p.institucion().equals(institucion) ? new Parte(institucion, contacto) : p)
                .toList(), versiones, con.constancias, baja, borrado);
    }

    Acuerdo darDeBaja(Optional<Constancia> constancia, Instant cuando) {
        exigirActivo();
        return new Acuerdo(id, partes, versiones, registrar(constancia).constancias, Optional.of(cuando), borrado);
    }

    /** Quedan las instituciones, las fechas y quién hizo cada cosa. También es una baja. */
    Acuerdo borrarTextos(Instant cuando) {
        if (borrado) {
            throw new AcuerdoRechazado(Motivo.DE_BAJA, "Los textos de este acuerdo ya se borraron.");
        }
        return new Acuerdo(id, partes.stream().map(p -> new Parte(p.institucion(), Optional.empty())).toList(),
                versiones.stream().map(VersionAcuerdo::sinTexto).toList(),
                constancias.stream().map(Constancia::sinTexto).toList(), baja.or(() -> Optional.of(cuando)), true);
    }

    private void exigirActivo() {
        if (baja.isPresent()) {
            throw new AcuerdoRechazado(Motivo.DE_BAJA, "El acuerdo se dio de baja y ya no cambia. Se puede cargar otro.");
        }
    }

    private static AcuerdoRechazado resuelta() {
        return new AcuerdoRechazado(Motivo.VERSION_RESUELTA, "Esta versión ya no está pendiente. Volvé a cargar los acuerdos.");
    }

    private Acuerdo registrar(Optional<Constancia> constancia) {
        return new Acuerdo(id, partes, versiones, Stream.concat(constancias.stream(), constancia.stream()).toList(), baja, borrado);
    }

    private Acuerdo cambiar(int numero, UnaryOperator<VersionAcuerdo> cambio) {
        return conVersiones(versiones.stream().map(v -> v.numero() == numero ? cambio.apply(v) : v).toList());
    }

    private Acuerdo conVersiones(List<VersionAcuerdo> otras) {
        return new Acuerdo(id, partes, otras, constancias, baja, borrado);
    }
}
