package ar.encomunidad.directorio.postgres;

import ar.encomunidad.directorio.Atencion;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Recursero;
import ar.encomunidad.directorio.Sede;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.directorio.archivo.DirectorioEnArchivo;
import ar.encomunidad.directorio.postgres.Filas.ClaveDeAsignacion;
import ar.encomunidad.directorio.postgres.Filas.ClaveDeNecesidad;
import ar.encomunidad.directorio.postgres.Filas.ClaveDeRecursero;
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
import ar.encomunidad.directorio.postgres.Filas.FilaTipo;
import ar.encomunidad.directorio.postgres.Filas.Posicion;
import ar.encomunidad.red.Coordenada;
import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import jakarta.persistence.EntityManager;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Pasa el archivo del directorio a la base la primera vez. Corre antes de que la API empiece a responder: si el archivo
 * tiene un error, no arranca y la base queda como estaba.
 */
@Component
class CargaInicial implements SmartInitializingSingleton {

    private static final Logger LOG = LoggerFactory.getLogger(CargaInicial.class);

    private final EntityManager base;
    private final TransactionTemplate transaccion;
    private final String ruta;

    CargaInicial(EntityManager base, TransactionTemplate transaccion, @Value("${encomunidad.directorio.ruta}") String ruta) {
        this.base = base;
        this.transaccion = transaccion;
        this.ruta = ruta;
    }

    @Override
    public void afterSingletonsInstantiated() {
        transaccion.executeWithoutResult(estado -> cargarSiEstaVacia());
    }

    private void cargarSiEstaVacia() {
        long cargadas = base.createQuery("select count(i) from FilaInstitucion i", Long.class).getSingleResult();
        if (cargadas > 0) {
            LOG.info("La base ya tiene {} instituciones: el archivo del directorio no se vuelve a cargar", cargadas);
            return;
        }
        Directorio archivo = DirectorioEnArchivo.leer(ruta);
        guardarCatalogos(archivo);
        guardarFichas(archivo.fichas());
        LOG.info("Se cargaron {} instituciones desde el archivo del directorio", archivo.fichas().size());
    }

    private void guardarCatalogos(Directorio archivo) {
        for (Localidad l : archivo.localidades()) {
            FilaLocalidad fila = new FilaLocalidad();
            fila.nombre = l.nombre();
            fila.perimetro = archivo.perimetro(l).map(PerimetroJson::escribir).orElse(null);
            base.persist(fila);
        }
        int orden = 0;
        for (Recursero r : archivo.recurseros()) {
            FilaRecursero fila = new FilaRecursero();
            fila.clave = r.clave();
            fila.nombre = r.nombre();
            fila.anio = r.anio().isPresent() ? r.anio().getAsInt() : null;
            fila.orden = orden++;
            base.persist(fila);
        }
        archivo.fichas().stream().map(f -> f.institucion().tipo().nombre()).distinct().forEach(nombre -> {
            FilaTipo fila = new FilaTipo();
            fila.nombre = nombre;
            base.persist(fila);
        });
        archivo.fichas().stream().flatMap(f -> f.institucion().funciones().stream()).distinct().forEach(f -> {
            FilaFuncion fila = new FilaFuncion();
            fila.codigo = f.codigo();
            fila.nombre = f.nombre();
            fila.siempreVisible = f.siempreVisible();
            base.persist(fila);
        });
        base.flush();
    }

    private void guardarFichas(List<Ficha> fichas) {
        Map<Fuente, UUID> fuentes = new HashMap<>();
        for (Ficha ficha : fichas) {
            UUID id = guardarInstitucion(ficha);
            guardarAtenciones(id, ficha);
            guardarRelaciones(id, ficha, fuentes);
            for (Dato d : ficha.datos()) {
                FilaDato fila = new FilaDato();
                fila.id = d.id();
                fila.institucion = id;
                fila.campo = d.campo();
                fila.valor = d.valor();
                fila.fuente = d.fuente().map(f -> guardarFuente(f, fuentes)).orElse(null);
                fila.vigencia = d.vigencia().estado();
                fila.vigenciaDesde = d.vigencia().desde().map(Fecha::iso).orElse(null);
                fila.aclaracion = d.aclaracion().orElse(null);
                base.persist(fila);
            }
        }
    }

    private UUID guardarInstitucion(Ficha ficha) {
        Institucion i = ficha.institucion();
        FilaInstitucion fila = new FilaInstitucion();
        fila.id = NumeroDelMvp.aIdentificador(i.id());
        fila.numeroMvp = i.id();
        fila.nombre = i.nombre();
        fila.tipo = i.tipo().nombre();
        fila.gestion = ficha.gestion().orElse(null);
        fila.revisada = ficha.revisada().map(Fecha::iso).orElse(null);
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
            if (a.principal()) {
                ficha.institucion().funciones().forEach(f -> guardarCobertura(a, f));
            }
        }
    }

    /** El MVP no informa para qué localidades se cumple la función ni de dónde sale: quedan vacías. */
    private void guardarCobertura(Atencion atencion, Funcion funcion) {
        FilaCobertura fila = new FilaCobertura();
        fila.id = UUID.randomUUID();
        fila.atencion = atencion.id();
        fila.funcion = funcion.codigo();
        fila.vigencia = Vigencia.Estado.POR_CONFIRMAR;
        base.persist(fila);
    }

    private void guardarRelaciones(UUID institucion, Ficha ficha, Map<Fuente, UUID> fuentes) {
        for (int n = 0; n < ficha.alias().size(); n++) {
            FilaAlias fila = new FilaAlias();
            fila.clave = new Posicion(institucion, n);
            fila.alias = ficha.alias().get(n);
            base.persist(fila);
        }
        for (int n = 0; n < ficha.fuentes().size(); n++) {
            FilaFuenteDeInstitucion fila = new FilaFuenteDeInstitucion();
            fila.clave = new Posicion(institucion, n);
            fila.fuente = guardarFuente(ficha.fuentes().get(n), fuentes);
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

    private UUID guardarFuente(Fuente fuente, Map<Fuente, UUID> guardadas) {
        return guardadas.computeIfAbsent(fuente, f -> {
            FilaFuente fila = new FilaFuente();
            fila.id = UUID.randomUUID();
            fila.nombre = f.nombre();
            fila.enlace = f.enlace().map(URI::toString).orElse(null);
            fila.fecha = f.fecha().map(Fecha::iso).orElse(null);
            base.persist(fila);
            return fila.id;
        });
    }
}
