package ar.encomunidad.directorio;

import java.util.Optional;
import java.util.UUID;

/** La única forma de cambiar el directorio. La usa solo la revisión, dentro de su transacción. */
public interface EdicionDelDirectorio {

    /** La ficha como está ahora. Nadie más puede editarla hasta que termine la transacción. */
    Optional<Ficha> paraEditar(UUID institucion);

    /** @param ficha con un UUID como id de su institución, y sin funciones: las coberturas se editan aparte */
    void agregarInstitucion(Ficha ficha);

    void agregarDato(UUID institucion, Dato dato);

    /** El dato queda como antecedente. */
    void descartarDato(UUID dato, Fecha desde);

    /** La localidad es la de la sede principal: su dirección y su punto no cambian. */
    void cambiarAtributo(UUID institucion, Atributo atributo, String valor);
}
