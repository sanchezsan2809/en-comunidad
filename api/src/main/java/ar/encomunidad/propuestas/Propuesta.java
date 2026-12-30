package ar.encomunidad.propuestas;

import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.propuestas.PropuestaRechazada.Motivo;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un cambio que alguien propone. No modifica el directorio.
 *
 * @param institucion vacía en un alta
 * @param valorVisto  lo que decía el atributo al enviarla. Vacío en los demás casos, o si no estaba informado
 * @param pedido      lo que pidió quien revisa
 * @param respuesta   lo que contestó quien la envió
 * @param version     sube con cada cambio
 */
public record Propuesta(UUID id, UUID autor, Instant creada, EstadoDePropuesta estado, long version,
        Optional<UUID> institucion, Contenido contenido, Optional<String> valorVisto, Fuente fuente,
        Optional<String> pedido, Optional<String> respuesta) {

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
        if (institucion.isEmpty() != contenido instanceof Contenido.Alta) {
            throw new IllegalArgumentException("solo un alta va sin institución");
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
        if (texto.isEmpty() && corregido.equals(contenido) && nuevaFuente.equals(fuente)) {
            throw PropuestaRechazada.invalida("Falta la respuesta: escribila o corregí lo que propusiste.");
        }
        return new Propuesta(id, autor, creada, EstadoDePropuesta.PENDIENTE, version + 1, institucion, corregido,
                valorVisto, nuevaFuente, pedido, texto);
    }
}
