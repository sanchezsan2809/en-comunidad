package ar.encomunidad.directorio;

import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Localidad;
import java.util.List;
import java.util.Optional;

/** Acceso de lectura al directorio. Quien lo usa no sabe si detrás hay un archivo o una base de datos. */
public interface Directorio {

    List<Ficha> fichas();

    Optional<Ficha> porId(String id);

    List<Localidad> localidades();

    /** Vacío si todavía no se cargó el perímetro de la localidad. */
    Optional<Perimetro> perimetro(Localidad localidad);

    List<Recursero> recurseros();

    /** El catálogo completo, por nombre: también las que todavía no cumple nadie. */
    List<Funcion> funciones();

    /** A quién se recurre donde nadie cumple la función. Vacío si no tiene (RN-01). */
    Optional<Funcion> respaldo(Funcion funcion);
}
