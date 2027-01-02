package ar.encomunidad.recorridos;

import static java.util.stream.Collectors.toMap;

import ar.encomunidad.auditoria.CambioDeRecorrido;
import ar.encomunidad.auditoria.CambioDeRecorrido.Que;
import ar.encomunidad.auditoria.HistorialDeRecorridos;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.recorridos.RecorridoRechazado.Motivo;
import ar.encomunidad.red.Funcion;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Mantiene las versiones de cada recorrido. Publicar retira la anterior, y todo lo que cambia junto ocurre en una sola
 * transacción. Quién puede hacerlo lo decide {@code web}.
 */
public final class EdicionDeRecorridos {

    private final VersionesDeRecorridos versiones;
    private final Directorio directorio;
    private final HistorialDeRecorridos historial;
    private final Transaccion transaccion;
    private final Clock reloj;

    /** @param reloj con la zona horaria de Pilar, para saber qué día es */
    public EdicionDeRecorridos(VersionesDeRecorridos versiones, Directorio directorio, HistorialDeRecorridos historial,
            Transaccion transaccion, Clock reloj) {
        this.versiones = versiones;
        this.directorio = directorio;
        this.historial = historial;
        this.transaccion = transaccion;
        this.reloj = reloj;
    }

    /**
     * Lo que se vio antes de publicar. Si algo cambió mientras tanto, no se publica.
     *
     * @param edicion   la del borrador
     * @param publicada la que se va a retirar, si hay
     */
    public record Visto(int edicion, Optional<UUID> publicada) {
    }

    /** @param cambios del más nuevo al más viejo */
    public record Detalle(VersionDeRecorrido version, Optional<UUID> publicada, boolean sePuedePublicar,
            List<CambioDeRecorrido> cambios) {
    }

    public List<VersionDeRecorrido> todas() {
        return versiones.todas();
    }

    public Detalle detalle(UUID id) {
        List<VersionDeRecorrido> todas = versiones.todas();
        VersionDeRecorrido version = elegir(todas, id);
        List<VersionDeRecorrido> deLaSituacion = todas.stream().filter(v -> mismaSituacion(v, version)).toList();
        return new Detalle(version, publicada(deLaSituacion).map(VersionDeRecorrido::id),
                version.recorrido().esBorrador() && !esAnterior(version, deLaSituacion), historial.de(id));
    }

    public Diferencias diferencias(UUID antes, UUID despues) {
        return Diferencias.entre(versiones.porId(antes).orElseThrow(RecorridoRechazado::inexistente).recorrido(),
                versiones.porId(despues).orElseThrow(RecorridoRechazado::inexistente).recorrido());
    }

    /** Un borrador igual a otra versión, en cualquier estado. */
    public VersionDeRecorrido crear(UUID desde, Usuario quien) {
        return transaccion.ejecutar(() -> {
            List<VersionDeRecorrido> todas = versiones.paraCambiar(desde);
            int numero = 1 + todas.stream().mapToInt(v -> v.recorrido().version()).max().orElse(0);
            VersionDeRecorrido nueva = new VersionDeRecorrido(UUID.randomUUID(), 1, elegir(todas, desde).recorrido().copiar(numero));
            versiones.agregar(nueva);
            registrar(nueva, Que.CREACION, quien);
            return nueva;
        });
    }

    /** @param edicion la que se abrió para editar */
    public VersionDeRecorrido guardar(UUID id, int edicion, ContenidoEscrito contenido) {
        return transaccion.ejecutar(() -> {
            VersionDeRecorrido version = borrador(versiones.paraCambiar(id), id, edicion);
            VersionDeRecorrido guardada = new VersionDeRecorrido(id, edicion + 1, contenido.en(version.recorrido(), funciones()));
            versiones.guardarBorrador(guardada);
            return guardada;
        });
    }

    /**
     * @param cargo         de quien lo validó, nunca su nombre
     * @param sinPersonas   si confirmó que no hay nombres ni datos de personas: después no se puede cambiar (ADR 15)
     */
    public VersionDeRecorrido publicar(UUID id, Visto visto, String cargo, LocalDate fecha, boolean sinPersonas, Usuario quien) {
        String validadoPor = ContenidoEscrito.texto("", "el cargo de quien lo validó", cargo, ContenidoEscrito.CORTO);
        if (fecha == null || fecha.isAfter(LocalDate.now(reloj))) {
            throw RecorridoRechazado.invalido("Falta la fecha en que se validó, que no puede ser futura.");
        }
        if (!sinPersonas) {
            throw RecorridoRechazado.invalido("Falta confirmar que no tiene nombres ni datos de personas.");
        }
        return transaccion.ejecutar(() -> {
            List<VersionDeRecorrido> todas = versiones.paraCambiar(id);
            VersionDeRecorrido version = borrador(todas, id, visto.edicion());
            Optional<VersionDeRecorrido> anterior = publicada(todas);
            if (!anterior.map(VersionDeRecorrido::id).equals(visto.publicada())) {
                throw new RecorridoRechazado(Motivo.PUBLICACION_VENCIDA,
                        "La versión publicada cambió mientras tanto. Revisá las diferencias antes de publicar.");
            }
            if (esAnterior(version, todas)) {
                throw new RecorridoRechazado(Motivo.BORRADOR_ANTERIOR,
                        "Ya se publicó una versión más nueva. Creá otra a partir de esta.");
            }
            // Primero se retira: la base no admite dos publicadas ni por un momento.
            anterior.ifPresent(a -> retirar(a, quien));
            VersionDeRecorrido publicada = version.con(version.recorrido().publicar(new Validacion(validadoPor, fecha)));
            versiones.guardarEstado(publicada);
            registrar(publicada, Que.PUBLICACION, quien);
            return publicada;
        });
    }

    /** Deja la situación sin recorrido público. */
    public VersionDeRecorrido retirar(UUID id, Usuario quien) {
        return transaccion.ejecutar(() -> {
            VersionDeRecorrido version = elegir(versiones.paraCambiar(id), id);
            if (version.recorrido().estado() != EstadoDeRecorrido.PUBLICADO) {
                throw new RecorridoRechazado(Motivo.NO_ESTA_PUBLICADO, "Esa versión no está publicada.");
            }
            return retirar(version, quien);
        });
    }

    private VersionDeRecorrido retirar(VersionDeRecorrido version, Usuario quien) {
        VersionDeRecorrido retirada = version.con(version.recorrido().retirar());
        versiones.guardarEstado(retirada);
        registrar(retirada, Que.RETIRO, quien);
        return retirada;
    }

    private void registrar(VersionDeRecorrido version, Que que, Usuario quien) {
        historial.registrar(new CambioDeRecorrido(UUID.randomUUID(), version.id(), que, quien.id(), quien.rol(), Instant.now(reloj)));
    }

    private Map<String, Funcion> funciones() {
        return directorio.funciones().stream().collect(toMap(Funcion::codigo, Function.identity()));
    }

    private static VersionDeRecorrido borrador(List<VersionDeRecorrido> todas, UUID id, int edicion) {
        VersionDeRecorrido version = elegir(todas, id);
        if (!version.recorrido().esBorrador()) {
            throw new RecorridoRechazado(Motivo.NO_ES_BORRADOR,
                    "Esta versión ya se publicó y no cambia. Para corregirla, creá otra.");
        }
        if (version.edicion() != edicion) {
            throw new RecorridoRechazado(Motivo.EDICION_VENCIDA, "Otra persona guardó cambios en este borrador mientras tanto.");
        }
        return version;
    }

    private static VersionDeRecorrido elegir(List<VersionDeRecorrido> todas, UUID id) {
        return todas.stream().filter(v -> v.id().equals(id)).findFirst().orElseThrow(RecorridoRechazado::inexistente);
    }

    private static Optional<VersionDeRecorrido> publicada(List<VersionDeRecorrido> todas) {
        return todas.stream().filter(v -> v.recorrido().estado() == EstadoDeRecorrido.PUBLICADO).findFirst();
    }

    /** Si ya se publicó una más nueva, aunque después se haya retirado. */
    private static boolean esAnterior(VersionDeRecorrido version, List<VersionDeRecorrido> todas) {
        return todas.stream().map(VersionDeRecorrido::recorrido)
                .anyMatch(r -> !r.esBorrador() && r.version() > version.recorrido().version());
    }

    private static boolean mismaSituacion(VersionDeRecorrido una, VersionDeRecorrido otra) {
        return una.recorrido().situacion().codigo().equals(otra.recorrido().situacion().codigo());
    }
}
