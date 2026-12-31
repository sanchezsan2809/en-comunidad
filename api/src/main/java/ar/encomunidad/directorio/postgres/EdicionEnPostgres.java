package ar.encomunidad.directorio.postgres;

import ar.encomunidad.directorio.Atributo;
import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.EdicionDelDirectorio;
import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.directorio.postgres.Filas.FilaCobertura;
import ar.encomunidad.directorio.postgres.Filas.FilaDato;
import ar.encomunidad.directorio.postgres.Filas.FilaInstitucion;
import ar.encomunidad.directorio.postgres.Filas.FilaSede;
import ar.encomunidad.red.Funcion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.net.URI;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** No abre transacciones: publicar siempre es parte de algo más. */
@Repository
@Transactional(propagation = Propagation.MANDATORY)
class EdicionEnPostgres implements EdicionDelDirectorio {

    private final EntityManager base;
    private final Directorio directorio;
    private final EscrituraDeFichas escritura;

    EdicionEnPostgres(EntityManager base, Directorio directorio, EscrituraDeFichas escritura) {
        this.base = base;
        this.directorio = directorio;
        this.escritura = escritura;
    }

    /** Primero bloquea y después lee: así ve lo que publicó quien tenía el bloqueo. */
    @Override
    public Optional<Ficha> paraEditar(UUID institucion) {
        return Optional.ofNullable(base.find(FilaInstitucion.class, institucion, LockModeType.PESSIMISTIC_WRITE))
                .flatMap(fila -> directorio.porId(institucion.toString()));
    }

    @Override
    public void agregarInstitucion(Ficha ficha) {
        escritura.guardar(ficha, UUID.fromString(ficha.institucion().id()), null, this::fuente);
    }

    @Override
    public void agregarDato(UUID institucion, Dato dato) {
        escritura.guardarDato(institucion, dato, this::fuente);
    }

    @Override
    public void descartarDato(UUID dato, Fecha desde) {
        FilaDato fila = base.find(FilaDato.class, dato);
        fila.vigencia = Vigencia.Estado.DESCARTADO;
        fila.vigenciaDesde = desde.iso();
    }

    @Override
    public Optional<Funcion> funcion(String codigo) {
        return directorio.funciones().stream().filter(f -> f.codigo().equals(codigo)).findFirst();
    }

    @Override
    public void guardarCobertura(Cobertura cobertura) {
        escritura.guardarCobertura(cobertura, this::fuente);
    }

    @Override
    public void descartarCobertura(UUID cobertura, Fecha desde) {
        FilaCobertura fila = base.find(FilaCobertura.class, cobertura);
        fila.vigencia = Vigencia.Estado.DESCARTADO;
        fila.vigenciaDesde = desde.iso();
    }

    @Override
    public void cambiarAtributo(UUID institucion, Atributo atributo, String valor) {
        FilaInstitucion fila = base.find(FilaInstitucion.class, institucion);
        switch (atributo) {
            case NOMBRE -> fila.nombre = valor;
            case TIPO -> fila.tipo = valor;
            case GESTION -> fila.gestion = Gestion.valueOf(valor);
            // Hoy cada sede es de una sola institución (ver EscrituraDeFichas).
            case LOCALIDAD -> base.createQuery("""
                            select s from FilaSede s, FilaAtencion a
                            where a.sede = s.id and a.principal and a.institucion = :id""", FilaSede.class)
                    .setParameter("id", institucion).getSingleResult().localidad = valor;
        }
    }

    /** La misma fuente se guarda una sola vez, aunque dos publicaciones la traigan al mismo tiempo. */
    private UUID fuente(Fuente fuente) {
        String enlace = fuente.enlace().map(URI::toString).orElse(null);
        String fecha = fuente.fecha().map(Fecha::iso).orElse(null);
        base.createNativeQuery("""
                        insert into fuente (id, nombre, enlace, fecha)
                        values (:id, :nombre, cast(:enlace as text), cast(:fecha as text)) on conflict do nothing""")
                .setParameter("id", UUID.randomUUID()).setParameter("nombre", fuente.nombre())
                .setParameter("enlace", enlace).setParameter("fecha", fecha).executeUpdate();
        return (UUID) base.createNativeQuery("""
                        select id from fuente where nombre = :nombre and enlace is not distinct from cast(:enlace as text)
                        and fecha is not distinct from cast(:fecha as text)""", UUID.class)
                .setParameter("nombre", fuente.nombre()).setParameter("enlace", enlace).setParameter("fecha", fecha)
                .getSingleResult();
    }
}
