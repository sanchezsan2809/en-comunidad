package ar.encomunidad.directorio;

import ar.encomunidad.red.Localidad;
import java.util.List;
import java.util.Optional;

/** Acceso de lectura al directorio. Quien lo usa no sabe si detrás hay un archivo o una base de datos. */
public interface Directorio {

    List<Ficha> fichas();

    Optional<Ficha> porId(String id);

    List<Localidad> localidades();

    List<Recursero> recurseros();
}
