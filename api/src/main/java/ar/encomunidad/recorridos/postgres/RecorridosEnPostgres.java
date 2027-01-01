package ar.encomunidad.recorridos.postgres;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toMap;

import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.recorridos.Condicion;
import ar.encomunidad.recorridos.Cuidado;
import ar.encomunidad.recorridos.Paso;
import ar.encomunidad.recorridos.Recorrido;
import ar.encomunidad.recorridos.Recorridos;
import ar.encomunidad.recorridos.Situacion;
import ar.encomunidad.recorridos.Validacion;
import ar.encomunidad.recorridos.VersionDeRecorrido;
import ar.encomunidad.recorridos.VersionesDeRecorridos;
import ar.encomunidad.recorridos.postgres.Filas.ClaveDeCuidado;
import ar.encomunidad.recorridos.postgres.Filas.ClaveDeTenerAMano;
import ar.encomunidad.recorridos.postgres.Filas.FilaCuidado;
import ar.encomunidad.recorridos.postgres.Filas.FilaPaso;
import ar.encomunidad.recorridos.postgres.Filas.FilaRecorrido;
import ar.encomunidad.recorridos.postgres.Filas.FilaSituacion;
import ar.encomunidad.recorridos.postgres.Filas.FilaTenerAMano;
import ar.encomunidad.red.Funcion;
import jakarta.persistence.EntityManager;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Lee cada tabla con una consulta y arma los recorridos en memoria, sobre una misma foto de la base. */
@Repository
class RecorridosEnPostgres implements Recorridos, VersionesDeRecorridos {

    private final EntityManager base;
    private final Directorio directorio;

    RecorridosEnPostgres(EntityManager base, Directorio directorio) {
        this.base = base;
        this.directorio = directorio;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Recorrido> todos() {
        return leer().stream().map(VersionDeRecorrido::recorrido).toList();
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<VersionDeRecorrido> todas() {
        return leer();
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<VersionDeRecorrido> porId(UUID id) {
        return leer().stream().filter(v -> v.id().equals(id)).findFirst();
    }

    /** Primero bloquea y después lee: así ve lo que hizo quien la tenía antes. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<VersionDeRecorrido> paraCambiar(UUID id) {
        List<?> situacion = base.createNativeQuery("""
                select codigo from situacion where codigo = (select situacion from recorrido where id = :id) for update""")
                .setParameter("id", id).getResultList();
        return leer().stream().filter(v -> situacion.contains(v.recorrido().situacion().codigo())).toList();
    }

    private List<VersionDeRecorrido> leer() {
        Map<String, Funcion> funciones = directorio.funciones().stream().collect(toMap(Funcion::codigo, f -> f));
        Map<String, Situacion> situaciones = filas(FilaSituacion.class, "f.codigo").collect(toMap(s -> s.codigo,
                s -> new Situacion(s.codigo, s.nombre, Optional.ofNullable(s.aclaracion))));
        Map<UUID, List<String>> aMano = filas(FilaTenerAMano.class, "f.clave.orden")
                .collect(groupingBy(t -> t.clave.paso(), mapping(t -> t.texto, toList())));
        Map<UUID, List<Paso>> pasos = filas(FilaPaso.class, "f.orden").collect(groupingBy(p -> p.recorrido,
                mapping(p -> new Paso(p.clave, p.orden, p.accion, p.pagina,
                        new Condicion(Optional.ofNullable(p.edad), Optional.ofNullable(p.gestion),
                                Optional.ofNullable(p.conEquipoDeOrientacion)),
                        Optional.ofNullable(p.destino).map(funciones::get), aMano.getOrDefault(p.id, List.of())), toList())));
        Map<UUID, List<Cuidado>> cuidados = filas(FilaCuidado.class, "f.clave.orden")
                .collect(groupingBy(c -> c.clave.recorrido(), mapping(c -> new Cuidado(c.texto, c.pagina), toList())));
        return filas(FilaRecorrido.class, "f.situacion, f.version")
                .map(r -> new VersionDeRecorrido(r.id, r.edicion, new Recorrido(situaciones.get(r.situacion), r.version, r.estado,
                        fuente(r), Optional.ofNullable(r.validadoPor).map(cargo -> new Validacion(cargo, r.validado)),
                        pasos.getOrDefault(r.id, List.of()), cuidados.getOrDefault(r.id, List.of()))))
                .toList();
    }

    /**
     * Guarda el primer borrador de una situación. Si ya tiene alguna versión no hace nada: desde ahí se mantiene en la web, y
     * el número que trae el archivo podría ser el de otra.
     *
     * @return si lo guardó
     */
    @Transactional(propagation = Propagation.MANDATORY)
    boolean agregarSiFalta(Recorrido nuevo) {
        if (base.find(FilaSituacion.class, nuevo.situacion().codigo()) != null) {
            return false;
        }
        FilaSituacion fila = new FilaSituacion();
        fila.codigo = nuevo.situacion().codigo();
        fila.nombre = nuevo.situacion().nombre();
        fila.aclaracion = nuevo.situacion().aclaracion().orElse(null);
        base.persist(fila);
        agregar(new VersionDeRecorrido(UUID.randomUUID(), 1, nuevo));
        return true;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void agregar(VersionDeRecorrido nueva) {
        Recorrido r = nueva.recorrido();
        if (!r.esBorrador()) {
            throw new IllegalArgumentException("Un recorrido empieza como borrador");
        }
        FilaRecorrido fila = new FilaRecorrido();
        fila.id = nueva.id();
        fila.situacion = r.situacion().codigo();
        fila.version = r.version();
        fila.estado = r.estado();
        fila.edicion = nueva.edicion();
        completarFuente(fila, r.fuente());
        base.persist(fila);
        agregarContenido(nueva);
    }

    /** Reemplaza el contenido entero: con pocos pasos, es más simple que buscar qué cambió. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void guardarBorrador(VersionDeRecorrido version) {
        for (String borrar : List.of(
                "delete from FilaTenerAMano t where t.clave.paso in (select p.id from FilaPaso p where p.recorrido = :id)",
                "delete from FilaPaso p where p.recorrido = :id",
                "delete from FilaCuidado c where c.clave.recorrido = :id")) {
            base.createQuery(borrar).setParameter("id", version.id()).executeUpdate();
        }
        // Lo borrado sigue en memoria y chocaría con lo nuevo.
        base.clear();
        FilaRecorrido fila = base.find(FilaRecorrido.class, version.id());
        fila.edicion = version.edicion();
        completarFuente(fila, version.recorrido().fuente());
        agregarContenido(version);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void guardarEstado(VersionDeRecorrido version) {
        FilaRecorrido fila = base.find(FilaRecorrido.class, version.id());
        fila.estado = version.recorrido().estado();
        fila.validadoPor = version.recorrido().validacion().map(Validacion::cargo).orElse(null);
        fila.validado = version.recorrido().validacion().map(Validacion::fecha).orElse(null);
        // Ahora y no al final: el orden entre retirar una y publicar otra importa.
        base.flush();
    }

    private static void completarFuente(FilaRecorrido fila, Fuente fuente) {
        fila.fuenteNombre = fuente.nombre();
        fila.fuenteEnlace = fuente.enlace().map(URI::toString).orElse(null);
        fila.fuenteFecha = fuente.fecha().map(Fecha::iso).orElse(null);
    }

    private void agregarContenido(VersionDeRecorrido version) {
        version.recorrido().pasos().forEach(paso -> agregarPaso(version.id(), paso));
        List<Cuidado> cuidados = version.recorrido().cuidados();
        for (int i = 0; i < cuidados.size(); i++) {
            FilaCuidado cuidado = new FilaCuidado();
            cuidado.clave = new ClaveDeCuidado(version.id(), i + 1);
            cuidado.texto = cuidados.get(i).texto();
            cuidado.pagina = cuidados.get(i).pagina();
            base.persist(cuidado);
        }
        base.flush();
    }

    private void agregarPaso(UUID recorrido, Paso paso) {
        FilaPaso fila = new FilaPaso();
        fila.id = UUID.randomUUID();
        fila.recorrido = recorrido;
        fila.clave = paso.clave();
        fila.orden = paso.orden();
        fila.accion = paso.accion();
        fila.pagina = paso.pagina();
        fila.edad = paso.condicion().edad().orElse(null);
        fila.gestion = paso.condicion().gestion().orElse(null);
        fila.conEquipoDeOrientacion = paso.condicion().conEquipoDeOrientacion().orElse(null);
        fila.destino = paso.destino().map(Funcion::codigo).orElse(null);
        base.persist(fila);
        for (int i = 0; i < paso.tenerAMano().size(); i++) {
            FilaTenerAMano aMano = new FilaTenerAMano();
            aMano.clave = new ClaveDeTenerAMano(fila.id, i + 1);
            aMano.texto = paso.tenerAMano().get(i);
            base.persist(aMano);
        }
    }

    private <T> Stream<T> filas(Class<T> tipo, String orden) {
        return base.createQuery("select f from " + tipo.getSimpleName() + " f order by " + orden, tipo).getResultList().stream();
    }

    private static Fuente fuente(FilaRecorrido r) {
        return new Fuente(r.fuenteNombre, Optional.ofNullable(r.fuenteEnlace).map(URI::create),
                Optional.ofNullable(r.fuenteFecha).map(Fecha::new));
    }
}
