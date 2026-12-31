package ar.encomunidad.propuestas;

import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.propuestas.Contenido.Alta;
import ar.encomunidad.propuestas.Contenido.Borrado;
import ar.encomunidad.propuestas.PropuestaRechazada.Motivo;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un cambio que alguien propone. Se publica al aprobarse.
 *
 * @param institucion vacía en un alta
 * @param valorVisto  lo que decía el atributo o la cobertura al enviarla. Vacío en los demás casos, o si no estaba
 * @param fuente      vacía solo si se borró lo propuesto
 * @param pedido      lo que pidió quien revisa
 * @param respuesta   lo que contestó quien la envió
 * @param resolucion  vacía mientras no se la aprueba ni se la rechaza
 * @param version     sube con cada cambio
 */
public record Propuesta(UUID id, UUID autor, Instant creada, EstadoDePropuesta estado, long version,
        Optional<UUID> institucion, Contenido contenido, Optional<String> valorVisto, Optional<Fuente> fuente,
        Optional<String> pedido, Optional<String> respuesta, Optional<Resolucion> resolucion) {

    /** @param motivo solo si se rechazó */
    public record Resolucion(UUID por, Instant cuando, Optional<MotivoDeRechazo> motivo) {
    }

    public Propuesta {
        Objects.requireNonNull(id);
        Objects.requireNonNull(autor);
        Objects.requireNonNull(creada);
        Objects.requireNonNull(estado);
        Objects.requireNonNull(institucion);
        Objects.requireNonNull(contenido);
        Objects.requireNonNull(valorVisto);
        Objects.requireNonNull(fuente);
        Objects.requireNonNull(pedido);
        Objects.requireNonNull(respuesta);
        Objects.requireNonNull(resolucion);
        boolean borrada = contenido instanceof Borrado;
        if (!borrada && institucion.isEmpty() != contenido instanceof Alta) {
            throw new IllegalArgumentException("solo un alta va sin institución");
        }
        if (fuente.isEmpty() != borrada) {
            throw new IllegalArgumentException("la fuente falta solo si se borró lo propuesto");
        }
        if (resolucion.isPresent() != (estado == EstadoDePropuesta.APROBADA || estado == EstadoDePropuesta.RECHAZADA)) {
            throw new IllegalArgumentException("la resolución no corresponde al estado");
        }
    }

    /** Vuelve a quedar pendiente, con lo que se corrigió o se contestó. */
    Propuesta completar(Contenido corregido, Fuente nuevaFuente, Optional<String> contestacion) {
        if (estado != EstadoDePropuesta.CON_DATOS_PEDIDOS) {
            throw new PropuestaRechazada(Motivo.SIN_PEDIDO, "Esta propuesta no espera una respuesta.");
        }
        if (!contenido.mismoTema(corregido)) {
            throw PropuestaRechazada.invalida("La respuesta tiene que ser sobre lo mismo. Para otra cosa, enviá otra propuesta.");
        }
        Optional<String> texto = contestacion.filter(c -> !c.isBlank()).map(c -> Texto.largo("la respuesta", c));
        if (texto.isEmpty() && corregido.equals(contenido) && Optional.of(nuevaFuente).equals(fuente)) {
            throw PropuestaRechazada.invalida("Falta la respuesta: escribila o corregí lo que propusiste.");
        }
        return new Propuesta(id, autor, creada, EstadoDePropuesta.PENDIENTE, version + 1, institucion, corregido,
                valorVisto, Optional.of(nuevaFuente), pedido, texto, Optional.empty());
    }

    /** La respuesta anterior se quita: contestaba otro pedido. */
    Propuesta pedirDatos(String nuevoPedido) {
        pasarA(EstadoDePropuesta.CON_DATOS_PEDIDOS);
        return new Propuesta(id, autor, creada, EstadoDePropuesta.CON_DATOS_PEDIDOS, version + 1, institucion, contenido,
                valorVisto, fuente, Optional.of(Texto.largo("qué falta", nuevoPedido)), Optional.empty(), Optional.empty());
    }

    Propuesta aprobar(UUID revisor, Instant cuando) {
        pasarA(EstadoDePropuesta.APROBADA);
        return new Propuesta(id, autor, creada, EstadoDePropuesta.APROBADA, version + 1, institucion, contenido,
                valorVisto, fuente, pedido, respuesta, Optional.of(new Resolucion(revisor, cuando, Optional.empty())));
    }

    /** Si tenía datos de una persona no queda ningún texto, tampoco lo que se pidió y se contestó. */
    Propuesta rechazar(UUID revisor, MotivoDeRechazo motivo, Instant cuando) {
        pasarA(EstadoDePropuesta.RECHAZADA);
        Optional<Resolucion> rechazo = Optional.of(new Resolucion(revisor, cuando, Optional.of(motivo)));
        return motivo == MotivoDeRechazo.DATOS_DE_UNA_PERSONA
                ? new Propuesta(id, autor, creada, EstadoDePropuesta.RECHAZADA, version + 1, institucion, new Borrado(),
                        Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), rechazo)
                : new Propuesta(id, autor, creada, EstadoDePropuesta.RECHAZADA, version + 1, institucion, contenido,
                        valorVisto, fuente, pedido, respuesta, rechazo);
    }

    /** La propia, solo si además representa a la institución. Un alta propia no: todavía no hay a quién representar. */
    public boolean laPuedeAprobar(Usuario usuario) {
        return usuario.puede(Rol.REVISION)
                && (!usuario.id().equals(autor) || institucion.filter(usuario::representaA).isPresent());
    }

    private void pasarA(EstadoDePropuesta otro) {
        if (!estado.puedePasarA(otro)) {
            throw new PropuestaRechazada(Motivo.TRANSICION, switch (estado) {
                case CON_DATOS_PEDIDOS -> "Primero tiene que responder quien la envió.";
                case APROBADA, RECHAZADA -> "La propuesta ya está resuelta.";
                case PENDIENTE -> "La propuesta ya está pendiente.";
            });
        }
    }
}
