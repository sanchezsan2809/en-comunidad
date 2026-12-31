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
 * @param atenciones dónde atiende. La principal da la localidad y el punto de la institución
 * @param gestion    vacía cuando la fuente no la informa
 * @param fuentes    respaldo general de la ficha. El de cada dato va en el dato
 * @param revisada   última revisión de documentos. No confirma los datos
 * @param datos      todos los informados, aunque se contradigan (RF-13)
 * @param coberturas qué funciones cumple y para qué localidades. También las descartadas, como los datos
 */
public record Ficha(
        Institucion institucion,
        List<Atencion> atenciones,
        List<String> alias,
        Optional<Gestion> gestion,
        List<Fuente> fuentes,
        Optional<Fecha> revisada,
        List<Dato> datos,
        List<Cobertura> coberturas) {

    public Ficha {
        Objects.requireNonNull(institucion, "institucion");
        Objects.requireNonNull(gestion, "gestion");
        Objects.requireNonNull(revisada, "revisada");
        atenciones = List.copyOf(atenciones);
        alias = List.copyOf(alias);
        fuentes = List.copyOf(fuentes);
        datos = List.copyOf(datos);
        coberturas = List.copyOf(coberturas);
        if (atenciones.stream().filter(Atencion::principal).count() != 1) {
            throw new IllegalArgumentException("Tiene que haber una sola atención principal");
        }
        Sede principal = principal(atenciones).sede();
        if (!principal.localidad().equals(institucion.localidad()) || !principal.punto().equals(institucion.punto())) {
            throw new IllegalArgumentException("La institución no está ubicada en su sede principal");
        }
        if (!atenciones.containsAll(coberturas.stream().map(Cobertura::atencion).toList())) {
            throw new IllegalArgumentException("Hay una cobertura de otra atención");
        }
        if (!institucion.funciones().equals(Cobertura.funciones(coberturas))) {
            throw new IllegalArgumentException("Las funciones de la institución no son las de sus coberturas vigentes");
        }
    }

    public Atencion atencionPrincipal() {
        return principal(atenciones);
    }

    /** La de la atención principal, también si está descartada: hay una sola por función. */
    public Optional<Cobertura> cobertura(String funcion) {
        return coberturas.stream()
                .filter(c -> c.atencion().principal() && c.funcion().codigo().equals(funcion)).findFirst();
    }

    /** La de la sede principal. */
    public Optional<String> direccion() {
        return atencionPrincipal().sede().direccion();
    }

    /** La del punto de la sede principal. */
    public Optional<Precision> precision() {
        return atencionPrincipal().sede().precision();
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
        if (campo == Campo.DIRECCION && direccion().isPresent()) {
            valores.add(comparable(direccion().get()));
            origenes.add(fuentes);
        }
        return valores.size() > 1 && origenes.size() > 1;
    }

    /** Compara también con sus otros nombres, sin mayúsculas, tildes, puntuación ni espacios. */
    public boolean seLlama(String nombre) {
        return comparable(institucion.nombre()).equals(comparable(nombre))
                || alias.stream().anyMatch(a -> comparable(a).equals(comparable(nombre)));
    }

    private static Atencion principal(List<Atencion> atenciones) {
        return atenciones.stream().filter(Atencion::principal).findFirst().orElseThrow();
    }

    private static String comparable(String valor) {
        return BusquedaPorTexto.normalizar(valor).replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
