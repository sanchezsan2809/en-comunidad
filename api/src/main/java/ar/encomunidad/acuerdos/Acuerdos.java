package ar.encomunidad.acuerdos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Dónde se guardan los acuerdos. */
public interface Acuerdos {

    /** Los de una institución, del más nuevo al más viejo. Son los mismos desde cualquiera de las dos. */
    List<Acuerdo> de(UUID institucion);

    Optional<Acuerdo> porId(UUID id);

    /** Nadie más puede cambiarlo hasta que termine la transacción. */
    Optional<Acuerdo> paraCambiar(UUID id);

    void agregar(Acuerdo acuerdo);

    /** Dentro de la transacción en la que se lo pidió para cambiar. */
    void actualizar(Acuerdo acuerdo);
}
