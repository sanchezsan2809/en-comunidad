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
import ar.encomunidad.recorridos.EstadoDeRecorrido;
import ar.encomunidad.recorridos.Paso;
import ar.encomunidad.recorridos.Recorrido;
import ar.encomunidad.recorridos.Recorridos;
import ar.encomunidad.recorridos.Situacion;
import ar.encomunidad.recorridos.Validacion;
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
class RecorridosEnPostgres implements Recorridos {

    private final EntityManager base;
    private final Directorio directorio;

    RecorridosEnPostgres(EntityManager base, Directorio directorio) {
        this.base = base;
        this.directorio = directorio;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<Recorrido> todos() {
        Map<String, Funcion> funciones = directorio.funciones().stream().collect(toMap(Funcion::codigo, f -> f));
        Map<String, Situacion> situaciones = filas(FilaSituacion.class, "f.codigo").collect(toMap(s -> s.codigo,
                s -> new Situacion(s.codigo, s.nombre, Optional.ofNullable(s.aclaracion))));
        Map<UUID, List<String>> aMano = filas(FilaTenerAMano.class, "f.clave.orden")
                .collect(groupingBy(t -> t.clave.paso(), mapping(t -> t.texto, toList())));
        Map<UUID, List<Paso>> pasos = filas(FilaPaso.class, "f.orden").collect(groupingBy(p -> p.recorrido,
                mapping(p -> new Paso(p.orden, p.accion, p.pagina,
                        new Condicion(Optional.ofNullable(p.edad), Optional.ofNullable(p.gestion),
                                Optional.ofNullable(p.conEquipoDeOrientacion)),
                        Optional.ofNullable(p.destino).map(funciones::get), aMano.getOrDefault(p.id, List.of())), toList())));
        Map<UUID, List<Cuidado>> cuidados = filas(FilaCuidado.class, "f.clave.orden")
                .collect(groupingBy(c -> c.clave.recorrido(), mapping(c -> new Cuidado(c.texto, c.pagina), toList())));
        return filas(FilaRecorrido.class, "f.situacion, f.version")
                .map(r -> new Recorrido(situaciones.get(r.situacion), r.version, r.estado, fuente(r),
                        Optional.ofNullable(r.validadoPor).map(cargo -> new Validacion(cargo, r.validado)),
                        pasos.getOrDefault(r.id, List.of()), cuidados.getOrDefault(r.id, List.of())))
                .toList();
    }

    /**
     * Guarda un borrador, salvo que esa versión ya esté: lo que hay en la base no se pisa.
     *
     * @return si lo guardó
     */
    @Transactional(propagation = Propagation.MANDATORY)
    boolean agregarSiFalta(Recorrido nuevo) {
        if (nuevo.estado() != EstadoDeRecorrido.BORRADOR) {
            throw new IllegalArgumentException("Un recorrido empieza como borrador");
        }
        String situacion = nuevo.situacion().codigo();
        boolean esta = filas(FilaRecorrido.class, "f.version")
                .anyMatch(r -> r.situacion.equals(situacion) && r.version == nuevo.version());
        if (esta) {
            return false;
        }
        if (base.find(FilaSituacion.class, situacion) == null) {
            FilaSituacion fila = new FilaSituacion();
            fila.codigo = situacion;
            fila.nombre = nuevo.situacion().nombre();
            fila.aclaracion = nuevo.situacion().aclaracion().orElse(null);
            base.persist(fila);
        }
        FilaRecorrido fila = new FilaRecorrido();
        fila.id = UUID.randomUUID();
        fila.situacion = situacion;
        fila.version = nuevo.version();
        fila.estado = nuevo.estado();
        fila.fuenteNombre = nuevo.fuente().nombre();
        fila.fuenteEnlace = nuevo.fuente().enlace().map(URI::toString).orElse(null);
        fila.fuenteFecha = nuevo.fuente().fecha().map(Fecha::iso).orElse(null);
        base.persist(fila);
        nuevo.pasos().forEach(paso -> agregarPaso(fila.id, paso));
        for (int i = 0; i < nuevo.cuidados().size(); i++) {
            FilaCuidado cuidado = new FilaCuidado();
            cuidado.clave = new ClaveDeCuidado(fila.id, i + 1);
            cuidado.texto = nuevo.cuidados().get(i).texto();
            cuidado.pagina = nuevo.cuidados().get(i).pagina();
            base.persist(cuidado);
        }
        base.flush();
        return true;
    }

    private void agregarPaso(UUID recorrido, Paso paso) {
        FilaPaso fila = new FilaPaso();
        fila.id = UUID.randomUUID();
        fila.recorrido = recorrido;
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
