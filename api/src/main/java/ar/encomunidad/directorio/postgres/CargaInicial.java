package ar.encomunidad.directorio.postgres;

import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Recursero;
import ar.encomunidad.directorio.archivo.DirectorioEnArchivo;
import ar.encomunidad.directorio.postgres.Filas.FilaFuncion;
import ar.encomunidad.directorio.postgres.Filas.FilaInstitucion;
import ar.encomunidad.directorio.postgres.Filas.FilaLocalidad;
import ar.encomunidad.directorio.postgres.Filas.FilaRecursero;
import ar.encomunidad.directorio.postgres.Filas.FilaTipo;
import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Localidad;
import jakarta.persistence.EntityManager;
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
    private final EscrituraDeFichas escritura;
    private final String ruta;

    CargaInicial(EntityManager base, TransactionTemplate transaccion, EscrituraDeFichas escritura,
            @Value("${encomunidad.directorio.ruta}") String ruta) {
        this.base = base;
        this.transaccion = transaccion;
        this.escritura = escritura;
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
        archivo.fichas().stream().flatMap(f -> f.institucion().funciones().stream()).distinct().forEach(this::guardarFuncion);
        base.flush();
    }

    /**
     * Puede estar sembrada por una migración. Alcanza con buscarla por código: sale del nombre, así que dos nombres iguales
     * dan el mismo. Se conserva el nombre del catálogo, y si es distrital, que el archivo no dice;
     * si es siempre visible lo decide el archivo.
     */
    private void guardarFuncion(Funcion f) {
        FilaFuncion fila = base.find(FilaFuncion.class, f.codigo());
        if (fila == null) {
            fila = new FilaFuncion();
            fila.codigo = f.codigo();
            fila.nombre = f.nombre();
            base.persist(fila);
        }
        fila.siempreVisible = f.siempreVisible();
    }

    private void guardarFichas(List<Ficha> fichas) {
        Map<Fuente, UUID> fuentes = new HashMap<>();
        for (Ficha ficha : fichas) {
            String numero = ficha.institucion().id();
            escritura.guardar(ficha, NumeroDelMvp.aIdentificador(numero), numero,
                    fuente -> fuentes.computeIfAbsent(fuente, escritura::guardarFuente));
        }
    }
}
