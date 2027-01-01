package ar.encomunidad.recorridos;

import ar.encomunidad.directorio.Fuente;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Los pasos que una fuente indica ante una situación. El orden es orientativo (RN-07).
 *
 * @param validacion vacía solo en un borrador
 */
public record Recorrido(Situacion situacion, int version, EstadoDeRecorrido estado, Fuente fuente,
        Optional<Validacion> validacion, List<Paso> pasos, List<Cuidado> cuidados) {

    public Recorrido {
        Objects.requireNonNull(situacion, "situacion");
        Objects.requireNonNull(fuente, "fuente");
        pasos = List.copyOf(pasos);
        cuidados = List.copyOf(cuidados);
        if (version < 1) {
            throw new IllegalArgumentException("La versión empieza en 1");
        }
        if (validacion.isPresent() == (estado == EstadoDeRecorrido.BORRADOR)) {
            throw new IllegalArgumentException("Un borrador no está validado, y todo lo demás sí");
        }
        if (pasos.isEmpty() || !IntStream.rangeClosed(1, pasos.size()).boxed().toList()
                .equals(pasos.stream().map(Paso::orden).toList())) {
            throw new IllegalArgumentException("Los pasos van en orden, desde el 1 y sin saltos");
        }
        if (pasos.stream().map(Paso::clave).distinct().count() < pasos.size()) {
            throw new IllegalArgumentException("Dos pasos no pueden ser el mismo");
        }
    }

    /** Otra versión, para corregir esta. Empieza igual y sin validar. */
    public Recorrido copiar(int nueva) {
        return new Recorrido(situacion, nueva, EstadoDeRecorrido.BORRADOR, fuente, Optional.empty(), pasos, cuidados);
    }

    /** La situación no cambia: es la misma para todas las versiones. */
    public Recorrido editar(Fuente otra, List<Paso> otrosPasos, List<Cuidado> otrosCuidados) {
        if (!esBorrador()) {
            throw new IllegalStateException("Un recorrido " + estado + " no se edita");
        }
        return new Recorrido(situacion, version, estado, otra, validacion, otrosPasos, otrosCuidados);
    }

    public Recorrido publicar(Validacion por) {
        return en(EstadoDeRecorrido.PUBLICADO, por);
    }

    /** Conserva quién lo había validado. */
    public Recorrido retirar() {
        return en(EstadoDeRecorrido.RETIRADO, validacion.orElse(null));
    }

    public boolean esBorrador() {
        return estado == EstadoDeRecorrido.BORRADOR;
    }

    private Recorrido en(EstadoDeRecorrido otro, Validacion por) {
        if (!estado.puedePasarA(otro)) {
            throw new IllegalStateException("Un recorrido " + estado + " no puede pasar a " + otro);
        }
        return new Recorrido(situacion, version, otro, fuente, Optional.of(por), pasos, cuidados);
    }
}
