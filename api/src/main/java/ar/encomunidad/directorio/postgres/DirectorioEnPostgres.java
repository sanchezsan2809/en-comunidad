package ar.encomunidad.directorio.postgres;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

import ar.encomunidad.directorio.Atencion;
import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Perimetro;
import ar.encomunidad.directorio.Recursero;
import ar.encomunidad.directorio.Sede;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.directorio.postgres.Filas.FilaAlias;
import ar.encomunidad.directorio.postgres.Filas.FilaAsignacion;
import ar.encomunidad.directorio.postgres.Filas.FilaAtencion;
import ar.encomunidad.directorio.postgres.Filas.FilaCobertura;
import ar.encomunidad.directorio.postgres.Filas.FilaDato;
import ar.encomunidad.directorio.postgres.Filas.FilaFuente;
import ar.encomunidad.directorio.postgres.Filas.FilaFuenteDeInstitucion;
import ar.encomunidad.directorio.postgres.Filas.FilaFuncion;
import ar.encomunidad.directorio.postgres.Filas.FilaInstitucion;
import ar.encomunidad.directorio.postgres.Filas.FilaLocalidad;
import ar.encomunidad.directorio.postgres.Filas.FilaNecesidad;
import ar.encomunidad.directorio.postgres.Filas.FilaRecursero;
import ar.encomunidad.directorio.postgres.Filas.FilaRecurseroDeInstitucion;
import ar.encomunidad.directorio.postgres.Filas.FilaSede;
import ar.encomunidad.directorio.postgres.Filas.FilaTerritorio;
import ar.encomunidad.red.Coordenada;
import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.Necesidad;
import ar.encomunidad.red.TipoInstitucion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Directorio en PostgreSQL. Lee cada tabla con una consulta y arma las fichas en memoria: la cantidad de consultas no
 * depende de cuántas fichas haya.
 *
 * <p>Como son varias consultas, todas ven la misma foto de la base (REPEATABLE READ). Si no, una publicación en el medio
 * dejaría una ficha a medio cambiar.
 */
@Repository
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
class DirectorioEnPostgres implements Directorio {

    private final EntityManager base;

    DirectorioEnPostgres(EntityManager base) {
        this.base = base;
    }

    @Override
    public List<Ficha> fichas() {
        return leer(Optional.empty());
    }

    @Override
    public Optional<Ficha> porId(String id) {
        return identificador(id).flatMap(uuid -> leer(Optional.of(uuid)).stream().findFirst());
    }

    @Override
    public List<Localidad> localidades() {
        return base.createQuery("select l.nombre from FilaLocalidad l order by l.nombre", String.class)
                .getResultStream().map(Localidad::new).toList();
    }

    @Override
    public Optional<Perimetro> perimetro(Localidad localidad) {
        return Optional.ofNullable(base.find(FilaLocalidad.class, localidad.nombre()))
                .map(l -> l.perimetro)
                .map(PerimetroJson::leer);
    }

    @Override
    public List<Recursero> recurseros() {
        return base.createQuery("select r from FilaRecursero r order by r.orden", FilaRecursero.class).getResultStream()
                .map(r -> new Recursero(r.clave, r.nombre, r.anio == null ? OptionalInt.empty() : OptionalInt.of(r.anio)))
                .toList();
    }

    @Override
    public List<Funcion> funciones() {
        return base.createQuery("select f from FilaFuncion f order by f.nombre", FilaFuncion.class).getResultStream()
                .map(DirectorioEnPostgres::funcion).toList();
    }

    @Override
    public Optional<Funcion> respaldo(Funcion funcion) {
        return Optional.ofNullable(base.find(FilaFuncion.class, funcion.codigo())).map(f -> f.respaldo)
                .map(codigo -> funcion(base.find(FilaFuncion.class, codigo)));
    }

    /** Un texto que no es un UUID no es de ninguna institución: no es un error. */
    private static Optional<UUID> identificador(String id) {
        try {
            return Optional.of(UUID.fromString(id)).filter(u -> u.toString().equalsIgnoreCase(id));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** @param una vacía para leerlas todas */
    private List<Ficha> leer(Optional<UUID> una) {
        List<FilaInstitucion> instituciones =
                filas(FilaInstitucion.class, una, "f.id = :id", "f.nombre, f.id").toList();
        if (instituciones.isEmpty()) {
            return List.of();
        }
        Map<UUID, Fuente> fuentes = filas(FilaFuente.class, una, """
                f.id in (select d.fuente from FilaDato d where d.institucion = :id)
                or f.id in (select i.fuente from FilaFuenteDeInstitucion i where i.clave.institucion = :id)
                or f.id in (select c.fuente from FilaCobertura c, FilaAtencion a
                            where c.atencion = a.id and a.institucion = :id)""", "f.id")
                .collect(toMap(f -> f.id, DirectorioEnPostgres::fuente));
        Map<UUID, Sede> sedes = filas(FilaSede.class, una,
                "f.id in (select a.sede from FilaAtencion a where a.institucion = :id)", "f.id")
                .collect(toMap(s -> s.id, DirectorioEnPostgres::sede));
        Map<UUID, List<Atencion>> atenciones = filas(FilaAtencion.class, una, "f.institucion = :id", "f.principal desc, f.id")
                .collect(groupingBy(a -> a.institucion,
                        mapping(a -> new Atencion(a.id, sedes.get(a.sede), a.principal), toList())));
        Map<UUID, List<Cobertura>> coberturas = coberturasPorAtencion(una, atenciones, fuentes);
        Map<UUID, List<Dato>> datos = filas(FilaDato.class, una, "f.institucion = :id", "f.orden")
                .collect(groupingBy(d -> d.institucion, mapping(d -> dato(d, fuentes), toList())));
        Map<UUID, List<String>> alias = filas(FilaAlias.class, una, "f.clave.institucion = :id", "f.clave.orden")
                .collect(groupingBy(a -> a.clave.institucion(), mapping(a -> a.alias, toList())));
        Map<UUID, List<Fuente>> generales =
                filas(FilaFuenteDeInstitucion.class, una, "f.clave.institucion = :id", "f.clave.orden")
                        .collect(groupingBy(f -> f.clave.institucion(), mapping(f -> fuentes.get(f.fuente), toList())));
        Map<UUID, Set<Necesidad>> necesidades =
                filas(FilaNecesidad.class, una, "f.clave.institucion = :id", "f.clave.necesidad")
                        .collect(groupingBy(n -> n.clave.institucion(), mapping(n -> n.clave.necesidad(), toSet())));
        Map<UUID, Map<String, Set<Localidad>>> recurseros = recurserosPorInstitucion(una);

        return instituciones.stream().map(i -> {
            List<Atencion> propias = atenciones.getOrDefault(i.id, List.of());
            Sede principal = propias.stream().filter(Atencion::principal).findFirst().orElseThrow().sede();
            List<Cobertura> cumplidas =
                    propias.stream().flatMap(a -> coberturas.getOrDefault(a.id(), List.of()).stream()).toList();
            Institucion institucion = new Institucion(i.id.toString(), i.nombre, principal.localidad(),
                    new TipoInstitucion(i.tipo), principal.punto(),
                    Cobertura.funciones(cumplidas),
                    necesidades.getOrDefault(i.id, Set.of()), recurseros.getOrDefault(i.id, Map.of()));
            return new Ficha(institucion, propias, alias.getOrDefault(i.id, List.of()), Optional.ofNullable(i.gestion),
                    generales.getOrDefault(i.id, List.of()), Optional.ofNullable(i.revisada).map(Fecha::new),
                    datos.getOrDefault(i.id, List.of()), cumplidas);
        }).toList();
    }

    private Map<UUID, List<Cobertura>> coberturasPorAtencion(
            Optional<UUID> una, Map<UUID, List<Atencion>> atenciones, Map<UUID, Fuente> fuentes) {
        Map<String, Funcion> funciones = funciones().stream().collect(toMap(Funcion::codigo, f -> f));
        Map<UUID, Atencion> porId = atenciones.values().stream().flatMap(List::stream).collect(toMap(Atencion::id, a -> a));
        String deUna = "select a.id from FilaAtencion a where a.institucion = :id";
        Map<UUID, Set<Localidad>> territorios = filas(FilaTerritorio.class, una,
                "f.clave.cobertura in (select c.id from FilaCobertura c where c.atencion in (" + deUna + "))",
                "f.clave.localidad")
                .collect(groupingBy(t -> t.clave.cobertura(), mapping(t -> new Localidad(t.clave.localidad()), toSet())));
        return filas(FilaCobertura.class, una, "f.atencion in (" + deUna + ")", "f.id")
                .map(c -> new Cobertura(c.id, porId.get(c.atencion), funciones.get(c.funcion),
                        territorios.getOrDefault(c.id, Set.of()), Optional.ofNullable(c.fuente).map(fuentes::get),
                        vigencia(c.vigencia, c.vigenciaDesde)))
                .collect(groupingBy(c -> c.atencion().id()));
    }

    /** Incluye los recurseros sin localidades asignadas. */
    private Map<UUID, Map<String, Set<Localidad>>> recurserosPorInstitucion(Optional<UUID> una) {
        Map<Filas.ClaveDeRecursero, Set<Localidad>> asignadas =
                filas(FilaAsignacion.class, una, "f.clave.institucion = :id", "f.clave.localidad")
                        .collect(groupingBy(
                                a -> new Filas.ClaveDeRecursero(a.clave.institucion(), a.clave.recursero()),
                                mapping(a -> new Localidad(a.clave.localidad()), toSet())));
        Map<UUID, Map<String, Set<Localidad>>> resultado = new HashMap<>();
        filas(FilaRecurseroDeInstitucion.class, una, "f.clave.institucion = :id", "f.clave.recursero")
                .forEach(r -> resultado.computeIfAbsent(r.clave.institucion(), i -> new HashMap<>())
                        .put(r.clave.recursero(), asignadas.getOrDefault(r.clave, Set.of())));
        return resultado;
    }

    /** Las condiciones y el orden son textos de esta clase. Lo que llega de afuera va siempre como parámetro. */
    private <T> Stream<T> filas(Class<T> tipo, Optional<UUID> una, String condicion, String orden) {
        TypedQuery<T> consulta = base.createQuery("select f from " + tipo.getSimpleName() + " f"
                + (una.isPresent() ? " where " + condicion : "") + " order by " + orden, tipo);
        una.ifPresent(id -> consulta.setParameter("id", id));
        return consulta.getResultList().stream();
    }

    private static Sede sede(FilaSede s) {
        return new Sede(s.id, new Localidad(s.localidad), Optional.ofNullable(s.direccion),
                s.latitud == null ? Optional.empty() : Optional.of(new Coordenada(s.latitud, s.longitud)),
                Optional.ofNullable(s.precision));
    }

    private static Funcion funcion(FilaFuncion f) {
        return new Funcion(f.codigo, f.nombre, f.siempreVisible, f.distrital);
    }

    private static Dato dato(FilaDato d, Map<UUID, Fuente> fuentes) {
        return new Dato(d.id, d.campo, d.valor, Optional.ofNullable(d.fuente).map(fuentes::get),
                vigencia(d.vigencia, d.vigenciaDesde), Optional.ofNullable(d.aclaracion));
    }

    private static Fuente fuente(FilaFuente f) {
        return new Fuente(f.nombre, Optional.ofNullable(f.enlace).map(URI::create),
                Optional.ofNullable(f.fecha).map(Fecha::new));
    }

    private static Vigencia vigencia(Vigencia.Estado estado, String desde) {
        return new Vigencia(estado, Optional.ofNullable(desde).map(Fecha::new));
    }
}
