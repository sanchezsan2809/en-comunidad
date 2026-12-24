package ar.encomunidad.directorio.archivo;

import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.directorio.Perimetro;
import ar.encomunidad.directorio.Precision;
import ar.encomunidad.directorio.Recursero;
import ar.encomunidad.directorio.archivo.ArchivoJson.GeometriaJson;
import ar.encomunidad.directorio.archivo.ArchivoJson.InstitucionJson;
import ar.encomunidad.directorio.archivo.ArchivoJson.RecurseroJson;
import ar.encomunidad.red.Coordenada;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.Necesidad;
import ar.encomunidad.red.ServicioEsencial;
import ar.encomunidad.red.TipoInstitucion;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Function;

/**
 * Convierte el JSON en fichas y junta todos los problemas en una sola pasada.
 * Los mensajes identifican la institución por id y campo, nunca por nombre.
 */
final class ValidadorDeArchivo {

    private final String ruta;
    private final List<String> problemas = new ArrayList<>();
    private final Map<String, Localidad> localidades = new LinkedHashMap<>();
    private final Map<String, Recursero> recurseros = new LinkedHashMap<>();

    ValidadorDeArchivo(String ruta) {
        this.ruta = ruta;
    }

    DirectorioEnArchivo validar(ArchivoJson archivo) {
        if (archivo == null) {
            throw new DirectorioInvalidoException(ruta, List.of("el archivo está vacío"));
        }
        for (String nombre : lista(archivo.localidades())) {
            if (vacio(nombre)) {
                problemas.add("localidades: hay un nombre vacío");
            } else {
                localidades.put(nombre, new Localidad(nombre));
            }
        }
        Map<Localidad, Perimetro> perimetros = new LinkedHashMap<>();
        if (archivo.perimetros() != null) {
            archivo.perimetros().forEach((nombre, geometria) ->
                    perimetro(nombre, geometria).ifPresent(p -> perimetros.put(localidades.get(nombre), p)));
        }
        for (RecurseroJson r : lista(archivo.recurseros())) {
            if (r == null || vacio(r.clave()) || vacio(r.nombre())) {
                problemas.add("recurseros: falta la clave o el nombre");
            } else {
                recurseros.put(r.clave(), new Recursero(r.clave(), r.nombre(),
                        r.anio() == null ? OptionalInt.empty() : OptionalInt.of(r.anio())));
            }
        }
        List<InstitucionJson> instituciones = lista(archivo.instituciones());
        if (instituciones.isEmpty()) {
            problemas.add("instituciones: no hay ninguna");
        }

        List<Ficha> fichas = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (int n = 0; n < instituciones.size(); n++) {
            InstitucionJson i = instituciones.get(n);
            if (i == null || vacio(i.id())) {
                problemas.add("institución en la posición " + (n + 1) + ", campo id: falta");
                continue;
            }
            if (!ids.add(i.id())) {
                problema(i, "id", "está repetido");
            }
            ficha(i).ifPresent(fichas::add);
        }
        if (!problemas.isEmpty()) {
            throw new DirectorioInvalidoException(ruta, problemas);
        }
        return new DirectorioEnArchivo(fichas, List.copyOf(localidades.values()), perimetros,
                List.copyOf(recurseros.values()));
    }

    /** Vacío si la localidad no existe o si la geometría está mal formada. */
    private Optional<Perimetro> perimetro(String nombre, GeometriaJson geometria) {
        String donde = "perimetros, localidad \"" + nombre + "\": ";
        if (!localidades.containsKey(nombre)) {
            problemas.add(donde + "no está en la lista de localidades");
            return Optional.empty();
        }
        try {
            return Optional.of(LectorDeGeometria.leer(geometria));
        } catch (IllegalArgumentException e) {
            problemas.add(donde + e.getMessage());
            return Optional.empty();
        }
    }

    /** Vacía si la institución tiene algún problema. */
    private Optional<Ficha> ficha(InstitucionJson i) {
        int antes = problemas.size();
        if (vacio(i.nombre())) {
            problema(i, "nombre", "falta");
        }
        if (vacio(i.tipo())) {
            problema(i, "tipo", "falta");
        }
        if (lista(i.alias()).stream().anyMatch(Objects::isNull)) {
            problema(i, "alias", "tiene un valor vacío");
        }
        Localidad localidad = localidad(i, "localidad", i.localidad());
        Optional<Coordenada> punto = punto(i);
        Optional<Precision> precision = opcion(i, "precision", i.precision(), Precision::valueOf);
        if (precision.isPresent() && i.latitud() == null && i.longitud() == null) {
            problema(i, "precision", "está informada, pero faltan las coordenadas");
        }
        Optional<Gestion> gestion = opcion(i, "gestion", i.gestion(), Gestion::valueOf);
        Set<Necesidad> necesidades = new LinkedHashSet<>();
        for (String n : lista(i.necesidades())) {
            try {
                necesidades.add(Necesidad.desdeEtiqueta(n));
            } catch (IllegalArgumentException e) {
                desconocido(i, "necesidades", n);
            }
        }
        Map<String, Set<Localidad>> asignadas = asignadas(i);
        if (problemas.size() > antes) {
            return Optional.empty();
        }
        Institucion institucion = new Institucion(i.id(), i.nombre(), localidad, new TipoInstitucion(i.tipo()), punto,
                texto(i.servicioEsencial()).map(ServicioEsencial::new), necesidades, asignadas);
        return Optional.of(new Ficha(institucion, texto(i.direccion()), lista(i.alias()), gestion, precision));
    }

    private Optional<Coordenada> punto(InstitucionJson i) {
        if (i.latitud() == null && i.longitud() == null) {
            return Optional.empty();
        }
        if (i.latitud() == null || i.longitud() == null) {
            problema(i, i.latitud() == null ? "latitud" : "longitud", "falta, pero está la otra coordenada");
            return Optional.empty();
        }
        try {
            return Optional.of(new Coordenada(i.latitud(), i.longitud()));
        } catch (IllegalArgumentException e) {
            boolean malaLatitud = !(Math.abs(i.latitud()) <= 90);
            problema(i, malaLatitud ? "latitud" : "longitud", "está fuera de rango");
            return Optional.empty();
        }
    }

    private Map<String, Set<Localidad>> asignadas(InstitucionJson i) {
        Map<String, Set<Localidad>> resultado = new LinkedHashMap<>();
        Map<String, List<String>> origen = i.recurseros() == null ? Map.of() : i.recurseros();
        origen.forEach((clave, nombres) -> {
            if (!recurseros.containsKey(clave)) {
                desconocido(i, "recurseros", clave);
            }
            Set<Localidad> conjunto = new LinkedHashSet<>();
            for (String nombre : lista(nombres)) {
                Localidad l = localidad(i, "recurseros." + clave, nombre);
                if (l != null) {
                    conjunto.add(l);
                }
            }
            resultado.put(clave, conjunto);
        });
        return resultado;
    }

    private Localidad localidad(InstitucionJson i, String campo, String nombre) {
        if (vacio(nombre)) {
            problema(i, campo, "falta la localidad");
            return null;
        }
        Localidad localidad = localidades.get(nombre);
        if (localidad == null) {
            problema(i, campo, "\"" + nombre + "\" no está en la lista de localidades");
        }
        return localidad;
    }

    private <T> Optional<T> opcion(InstitucionJson i, String campo, String valor, Function<String, T> convertir) {
        if (valor == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(convertir.apply(valor));
        } catch (IllegalArgumentException e) {
            desconocido(i, campo, valor);
            return Optional.empty();
        }
    }

    private void desconocido(InstitucionJson i, String campo, String valor) {
        problema(i, campo, "valor desconocido \"" + valor + "\"");
    }

    private void problema(InstitucionJson i, String campo, String detalle) {
        problemas.add("institución " + i.id() + ", campo " + campo + ": " + detalle);
    }

    private static Optional<String> texto(String valor) {
        return Optional.ofNullable(valor).filter(v -> !v.isBlank());
    }

    private static boolean vacio(String valor) {
        return valor == null || valor.isBlank();
    }

    private static <T> List<T> lista(List<T> valores) {
        return valores == null ? List.of() : valores;
    }
}
