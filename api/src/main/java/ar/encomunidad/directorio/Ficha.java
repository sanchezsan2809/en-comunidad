package ar.encomunidad.directorio;

import ar.encomunidad.red.Institucion;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Lo que el directorio publica de una institución: la del dominio más los datos que la consulta de red no necesita.
 * Los contactos son solo institucionales: los de personas se excluyen al exportar (ADR 11).
 *
 * @param gestion   vacía cuando la fuente no la informa
 * @param precision vacía cuando no se conoce o cuando la sede no tiene punto
 * @param fuentes   respaldo general de la ficha. El de cada dato va en el dato
 * @param revisada  última revisión de documentos. No confirma los datos
 * @param datos     todos los informados, aunque se contradigan (RF-13)
 */
public record Ficha(
        Institucion institucion,
        Optional<String> direccion,
        List<String> alias,
        Optional<Gestion> gestion,
        Optional<Precision> precision,
        List<Fuente> fuentes,
        Optional<Fecha> revisada,
        List<Dato> datos) {

    public Ficha {
        Objects.requireNonNull(institucion, "institucion");
        Objects.requireNonNull(direccion, "direccion");
        Objects.requireNonNull(gestion, "gestion");
        Objects.requireNonNull(precision, "precision");
        Objects.requireNonNull(revisada, "revisada");
        alias = List.copyOf(alias);
        fuentes = List.copyOf(fuentes);
        datos = List.copyOf(datos);
        if (precision.isPresent() && institucion.punto().isEmpty()) {
            throw new IllegalArgumentException("Hay precisión pero no hay coordenadas");
        }
    }

    /**
     * Si dos fuentes informan valores distintos de un campo que debería tener uno solo. Compara el texto sin mayúsculas,
     * tildes, puntuación ni espacios: no sabe que «Lun a vie» y «Lunes a viernes» son lo mismo. Ignora lo descartado.
     */
    public boolean fuentesDifieren(Campo campo) {
        if (!campo.esUnico()) {
            return false;
        }
        Set<String> valores = new HashSet<>();
        Set<Object> origenes = new HashSet<>();
        for (Dato dato : datos) {
            if (dato.campo() == campo && dato.vigencia().estado() != Vigencia.Estado.DESCARTADO) {
                valores.add(comparable(dato.valor()));
                origenes.add(dato.fuente());
            }
        }
        if (campo == Campo.DIRECCION && direccion.isPresent()) {
            valores.add(comparable(direccion.get()));
            origenes.add(fuentes);
        }
        return valores.size() > 1 && origenes.size() > 1;
    }

    private static String comparable(String valor) {
        return BusquedaPorTexto.normalizar(valor).replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
