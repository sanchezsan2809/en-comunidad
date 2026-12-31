package ar.encomunidad.recorridos;

import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.recorridos.RecorridoLocal.PasoLocal;
import ar.encomunidad.red.Institucion;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Stream;

/**
 * Qué hacer ante una situación desde una escuela. No guarda ni registra nada de lo que se consulta (ADR 12), y no evalúa
 * la gravedad (RN-08).
 *
 * <p>Los borradores solo aparecen si se piden. Quién puede pedirlos lo decide {@code web}: este módulo no conoce cuentas.
 */
public final class ConsultaDeRecorrido {

    private final Recorridos recorridos;
    private final Directorio directorio;

    public ConsultaDeRecorrido(Recorridos recorridos, Directorio directorio) {
        this.recorridos = recorridos;
        this.directorio = directorio;
    }

    /** De cada situación, el publicado y el último borrador, si es más nuevo. */
    public List<Recorrido> disponibles(boolean conBorradores) {
        List<Recorrido> visibles = visibles(conBorradores);
        return visibles.stream()
                .filter(r -> !r.esBorrador() || visibles.stream()
                        .noneMatch(otro -> mismaSituacion(otro, r.situacion().codigo()) && otro.version() > r.version()))
                .toList();
    }

    /**
     * @param version vacía para el publicado o, si no hay, el último borrador
     * @return vacío si no existe o si no se puede ver: quien llama no los distingue
     */
    public Optional<RecorridoLocal> para(String situacion, OptionalInt version, Institucion escuela, Contexto contexto,
            boolean conBorradores) {
        Stream<Recorrido> candidatos = visibles(conBorradores).stream().filter(r -> mismaSituacion(r, situacion))
                .filter(r -> version.isEmpty() || r.version() == version.getAsInt());
        return candidatos.max(Comparator.comparing((Recorrido r) -> !r.esBorrador()).thenComparing(Recorrido::version))
                .map(r -> enLaEscuela(r, escuela, contexto));
    }

    private List<Recorrido> visibles(boolean conBorradores) {
        return recorridos.todos().stream()
                .filter(r -> r.estado() == EstadoDeRecorrido.PUBLICADO || conBorradores && r.esBorrador()).toList();
    }

    private RecorridoLocal enLaEscuela(Recorrido recorrido, Institucion escuela, Contexto contexto) {
        ResolutorDeOrganismos resolutor = new ResolutorDeOrganismos(directorio);
        return new RecorridoLocal(recorrido, recorrido.pasos().stream()
                .filter(p -> p.condicion().admite(contexto))
                .map(p -> new PasoLocal(p, p.condicion().dependeDe(contexto),
                        p.destino().map(f -> resolutor.quienCumple(f, escuela.localidad()))))
                .toList());
    }

    private static boolean mismaSituacion(Recorrido recorrido, String codigo) {
        return recorrido.situacion().codigo().equals(codigo);
    }
}
