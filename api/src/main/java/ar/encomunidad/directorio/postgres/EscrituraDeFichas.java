package ar.encomunidad.directorio.postgres;

import ar.encomunidad.directorio.Atencion;
import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Sede;
import ar.encomunidad.directorio.postgres.Filas.ClaveDeAsignacion;
import ar.encomunidad.directorio.postgres.Filas.ClaveDeNecesidad;
import ar.encomunidad.directorio.postgres.Filas.ClaveDeRecursero;
import ar.encomunidad.directorio.postgres.Filas.ClaveDeTerritorio;
import ar.encomunidad.directorio.postgres.Filas.FilaAlias;
import ar.encomunidad.directorio.postgres.Filas.FilaAsignacion;
import ar.encomunidad.directorio.postgres.Filas.FilaAtencion;
import ar.encomunidad.directorio.postgres.Filas.FilaCobertura;
import ar.encomunidad.directorio.postgres.Filas.FilaDato;
import ar.encomunidad.directorio.postgres.Filas.FilaFuente;
import ar.encomunidad.directorio.postgres.Filas.FilaFuenteDeInstitucion;
import ar.encomunidad.directorio.postgres.Filas.FilaInstitucion;
import ar.encomunidad.directorio.postgres.Filas.FilaNecesidad;
import ar.encomunidad.directorio.postgres.Filas.FilaRecurseroDeInstitucion;
import ar.encomunidad.directorio.postgres.Filas.FilaSede;
import ar.encomunidad.directorio.postgres.Filas.FilaTerritorio;
import ar.encomunidad.directorio.postgres.Filas.Posicion;
import ar.encomunidad.red.Coordenada;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import jakarta.persistence.EntityManager;
import java.net.URI;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Guarda fichas completas. La usan la carga inicial y las altas que se aprueban. */
@Component
class EscrituraDeFichas {

    private final EntityManager base;

    EscrituraDeFichas(EntityManager base) {
        this.base = base;
    }

    /**
     * @param numeroMvp {@code null} si no viene del MVP
     * @param fuentes   da el id de una fuente, y la guarda si es nueva
     */
    void guardar(Ficha ficha, UUID id, String numeroMvp, Function<Fuente, UUID> fuentes) {
        Institucion i = ficha.institucion();
        FilaInstitucion fila = new FilaInstitucion();
        fila.id = id;
        fila.numeroMvp = numeroMvp;
        fila.nombre = i.nombre();
        fila.tipo = i.tipo().nombre();
        fila.gestion = ficha.gestion().orElse(null);
        fila.revisada = ficha.revisada().map(Fecha::iso).orElse(null);
        base.persist(fila);
        guardarAtenciones(id, ficha);
        guardarRelaciones(id, ficha, fuentes);
        ficha.datos().forEach(d -> guardarDato(id, d, fuentes));
        ficha.coberturas().forEach(c -> guardarCobertura(c, fuentes));
    }

    void guardarDato(UUID institucion, Dato d, Function<Fuente, UUID> fuentes) {
        FilaDato fila = new FilaDato();
        fila.id = d.id();
        fila.institucion = institucion;
        fila.campo = d.campo();
        fila.valor = d.valor();
        fila.fuente = d.fuente().map(fuentes).orElse(null);
        fila.vigencia = d.vigencia().estado();
        fila.vigenciaDesde = d.vigencia().desde().map(Fecha::iso).orElse(null);
        fila.aclaracion = d.aclaracion().orElse(null);
        base.persist(fila);
    }

    /** La reemplaza si ya está: hay una sola por atención y función. */
    void guardarCobertura(Cobertura c, Function<Fuente, UUID> fuentes) {
        FilaCobertura fila = Optional.ofNullable(base.find(FilaCobertura.class, c.id())).orElseGet(FilaCobertura::new);
        fila.id = c.id();
        fila.atencion = c.atencion().id();
        fila.funcion = c.funcion().codigo();
        fila.fuente = c.fuente().map(fuentes).orElse(null);
        fila.vigencia = c.vigencia().estado();
        fila.vigenciaDesde = c.vigencia().desde().map(Fecha::iso).orElse(null);
        base.persist(fila);
        guardarTerritorio(c);
    }

    /** Toca solo las localidades que cambian. */
    private void guardarTerritorio(Cobertura c) {
        Set<ClaveDeTerritorio> nuevas = c.localidades().stream().map(l -> new ClaveDeTerritorio(c.id(), l.nombre()))
                .collect(Collectors.toCollection(HashSet::new));
        base.createQuery("select t from FilaTerritorio t where t.clave.cobertura = :id", FilaTerritorio.class)
                .setParameter("id", c.id()).getResultList().forEach(anterior -> {
                    if (!nuevas.remove(anterior.clave)) {
                        base.remove(anterior);
                    }
                });
        nuevas.forEach(clave -> {
            FilaTerritorio fila = new FilaTerritorio();
            fila.clave = clave;
            base.persist(fila);
        });
    }

    UUID guardarFuente(Fuente f) {
        FilaFuente fila = new FilaFuente();
        fila.id = UUID.randomUUID();
        fila.nombre = f.nombre();
        fila.enlace = f.enlace().map(URI::toString).orElse(null);
        fila.fecha = f.fecha().map(Fecha::iso).orElse(null);
        base.persist(fila);
        return fila.id;
    }

    /** Una sede por ficha, aunque dos compartan el domicilio: unirlas es una decisión de quien revisa. */
    private void guardarAtenciones(UUID institucion, Ficha ficha) {
        for (Atencion a : ficha.atenciones()) {
            Sede s = a.sede();
            FilaSede sede = new FilaSede();
            sede.id = s.id();
            sede.localidad = s.localidad().nombre();
            sede.direccion = s.direccion().orElse(null);
            sede.latitud = s.punto().map(Coordenada::latitud).orElse(null);
            sede.longitud = s.punto().map(Coordenada::longitud).orElse(null);
            sede.precision = s.precision().orElse(null);
            base.persist(sede);
            FilaAtencion atencion = new FilaAtencion();
            atencion.id = a.id();
            atencion.institucion = institucion;
            atencion.sede = s.id();
            atencion.principal = a.principal();
            base.persist(atencion);
        }
    }

    private void guardarRelaciones(UUID institucion, Ficha ficha, Function<Fuente, UUID> fuentes) {
        for (int n = 0; n < ficha.alias().size(); n++) {
            FilaAlias fila = new FilaAlias();
            fila.clave = new Posicion(institucion, n);
            fila.alias = ficha.alias().get(n);
            base.persist(fila);
        }
        for (int n = 0; n < ficha.fuentes().size(); n++) {
            FilaFuenteDeInstitucion fila = new FilaFuenteDeInstitucion();
            fila.clave = new Posicion(institucion, n);
            fila.fuente = fuentes.apply(ficha.fuentes().get(n));
            base.persist(fila);
        }
        ficha.institucion().necesidades().forEach(n -> {
            FilaNecesidad fila = new FilaNecesidad();
            fila.clave = new ClaveDeNecesidad(institucion, n);
            base.persist(fila);
        });
        ficha.institucion().recurseros().forEach((recursero, localidades) -> {
            FilaRecurseroDeInstitucion fila = new FilaRecurseroDeInstitucion();
            fila.clave = new ClaveDeRecursero(institucion, recursero);
            base.persist(fila);
            for (Localidad l : localidades) {
                FilaAsignacion asignada = new FilaAsignacion();
                asignada.clave = new ClaveDeAsignacion(institucion, recursero, l.nombre());
                base.persist(asignada);
            }
        });
    }
}
