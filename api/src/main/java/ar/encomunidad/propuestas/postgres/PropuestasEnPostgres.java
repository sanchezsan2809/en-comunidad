package ar.encomunidad.propuestas.postgres;

import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.propuestas.Contenido;
import ar.encomunidad.propuestas.Contenido.Alta;
import ar.encomunidad.propuestas.Contenido.AvisoDeDato;
import ar.encomunidad.propuestas.Contenido.CorreccionDeAtributo;
import ar.encomunidad.propuestas.Contenido.CorreccionDeDato;
import ar.encomunidad.propuestas.Propuesta;
import ar.encomunidad.propuestas.PropuestaRechazada;
import ar.encomunidad.propuestas.PropuestaRechazada.Motivo;
import ar.encomunidad.propuestas.Propuestas;
import ar.encomunidad.propuestas.postgres.FilaPropuesta.Clase;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.TipoInstitucion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class PropuestasEnPostgres implements Propuestas {

    private final EntityManager base;

    PropuestasEnPostgres(EntityManager base) {
        this.base = base;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Propuesta> de(UUID autor) {
        return base.createQuery("select p from FilaPropuesta p where p.autor = :autor order by p.creada desc, p.id",
                        FilaPropuesta.class)
                .setParameter("autor", autor)
                .getResultStream().map(PropuestasEnPostgres::aPropuesta).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Propuesta> porId(UUID id) {
        return Optional.ofNullable(base.find(FilaPropuesta.class, id)).map(PropuestasEnPostgres::aPropuesta);
    }

    @Override
    @Transactional
    public void agregar(Propuesta propuesta) {
        FilaPropuesta fila = new FilaPropuesta();
        fila.id = propuesta.id();
        fila.autor = propuesta.autor();
        fila.creada = propuesta.creada();
        fila.institucion = propuesta.institucion().orElse(null);
        fila.valorVisto = propuesta.valorVisto().orElse(null);
        completar(fila, propuesta);
        base.persist(fila);
        try {
            base.flush();
        } catch (ConstraintViolationException e) {
            // Lo decide la base: comprobarlo antes no alcanza si llegan dos a la vez.
            if ("un_aviso_abierto".equals(e.getConstraintName())) {
                throw new PropuestaRechazada(Motivo.AVISO_REPETIDO, "Ya avisaste que este dato no funciona. Falta que lo revisen.");
            }
            throw e;
        }
    }

    @Override
    @Transactional
    public void actualizar(Propuesta propuesta) {
        FilaPropuesta fila = base.find(FilaPropuesta.class, propuesta.id(), LockModeType.PESSIMISTIC_WRITE);
        if (fila.version != propuesta.version() - 1) {
            throw new PropuestaRechazada(Motivo.MODIFICADA, "La propuesta cambió mientras la editabas. Volvé a abrirla.");
        }
        completar(fila, propuesta);
    }

    /** Lo que puede cambiar después de enviada. */
    private static void completar(FilaPropuesta fila, Propuesta propuesta) {
        fila.estado = propuesta.estado();
        fila.version = propuesta.version();
        fila.fuenteNombre = propuesta.fuente().nombre();
        fila.fuenteEnlace = propuesta.fuente().enlace().map(URI::toString).orElse(null);
        fila.fuenteFecha = propuesta.fuente().fecha().map(Fecha::iso).orElse(null);
        fila.pedido = propuesta.pedido().orElse(null);
        fila.respuesta = propuesta.respuesta().orElse(null);
        switch (propuesta.contenido()) {
            case Alta a -> {
                fila.clase = Clase.ALTA;
                fila.nombre = a.nombre();
                fila.localidad = a.localidad().nombre();
                fila.tipo = a.tipo().nombre();
                fila.direccion = a.direccion().orElse(null);
                fila.datos.keySet().retainAll(a.datos().keySet());
                fila.datos.putAll(a.datos());
            }
            case CorreccionDeDato c -> {
                fila.clase = Clase.DATO;
                fila.campo = c.campo();
                fila.valor = c.valor();
                fila.dato = c.reemplazaA().orElse(null);
            }
            case CorreccionDeAtributo c -> {
                fila.clase = Clase.ATRIBUTO;
                fila.atributo = c.atributo();
                fila.valor = c.valor();
            }
            case AvisoDeDato a -> {
                fila.clase = Clase.AVISO;
                fila.dato = a.dato();
            }
        }
    }

    private static Propuesta aPropuesta(FilaPropuesta f) {
        Contenido contenido = switch (f.clase) {
            case ALTA -> new Alta(f.nombre, new Localidad(f.localidad), new TipoInstitucion(f.tipo),
                    Optional.ofNullable(f.direccion), f.datos);
            case DATO -> new CorreccionDeDato(f.campo, f.valor, Optional.ofNullable(f.dato));
            case ATRIBUTO -> new CorreccionDeAtributo(f.atributo, f.valor);
            case AVISO -> new AvisoDeDato(f.dato);
        };
        Fuente fuente = new Fuente(f.fuenteNombre, Optional.ofNullable(f.fuenteEnlace).map(URI::create),
                Optional.ofNullable(f.fuenteFecha).map(Fecha::new));
        return new Propuesta(f.id, f.autor, f.creada, f.estado, f.version, Optional.ofNullable(f.institucion), contenido,
                Optional.ofNullable(f.valorVisto), fuente, Optional.ofNullable(f.pedido), Optional.ofNullable(f.respuesta));
    }
}
