package ar.encomunidad.directorio.archivo;

import ar.encomunidad.directorio.Atencion;
import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.directorio.Perimetro;
import ar.encomunidad.directorio.Precision;
import ar.encomunidad.directorio.Recursero;
import ar.encomunidad.directorio.Sede;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.directorio.archivo.ArchivoJson.DatoJson;
import ar.encomunidad.directorio.archivo.ArchivoJson.FuenteJson;
import ar.encomunidad.directorio.archivo.ArchivoJson.GeometriaJson;
import ar.encomunidad.directorio.archivo.ArchivoJson.InstitucionJson;
import ar.encomunidad.directorio.archivo.ArchivoJson.RecurseroJson;
import ar.encomunidad.red.Coordenada;
import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.Necesidad;
import ar.encomunidad.red.TipoInstitucion;
import java.net.URI;
import java.net.URISyntaxException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Convierte el JSON en fichas y junta todos los problemas en una sola pasada.
 * Los mensajes identifican la institución por id y campo. Nunca citan el valor: puede ser un dato personal.
 */
final class ValidadorDeArchivo {

    private final String ruta;
    private final List<String> problemas = new ArrayList<>();
    private final Map<String, Localidad> localidades = new LinkedHashMap<>();
    private final Map<String, Recursero> recurseros = new LinkedHashMap<>();
    private final Map<String, Funcion> funciones = new HashMap<>();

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
        } else if (instituciones.stream().allMatch(i -> i != null && i.datos() == null)) {
            // Un solo aviso en lugar de uno por institución. Arrancar igual mostraría todo sin contactos y sin explicación.
            throw new DirectorioInvalidoException(ruta,
                    List.of("es de una versión anterior, sin los datos con su fuente: hay que volver a exportarlo"));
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
        Optional<Funcion> funcion = funcion(i);
        Optional<Gestion> gestion = opcion(i, "gestion", i.gestion(), Gestion::valueOf);
        Set<Necesidad> necesidades = new LinkedHashSet<>();
        for (String n : lista(i.necesidades())) {
            try {
                necesidades.add(Necesidad.desdeEtiqueta(n));
            } catch (IllegalArgumentException e) {
                desconocido(i, "necesidades");
            }
        }
        Map<String, Set<Localidad>> asignadas = asignadas(i);
        Optional<Fecha> revisada = fecha(i, "revisada", i.revisada());
        List<Fuente> fuentes = new ArrayList<>();
        for (int n = 0; n < lista(i.fuentes()).size(); n++) {
            fuente(i, "fuentes[" + n + "]", i.fuentes().get(n)).ifPresent(fuentes::add);
        }
        List<Dato> datos = datos(i);
        if (problemas.size() > antes) {
            return Optional.empty();
        }
        Institucion institucion = new Institucion(i.id(), i.nombre(), localidad, new TipoInstitucion(i.tipo()), punto,
                funcion.stream().collect(Collectors.toSet()), necesidades, asignadas);
        Sede sede = new Sede(UUID.randomUUID(), localidad, texto(i.direccion()), punto, precision);
        Atencion principal = new Atencion(UUID.randomUUID(), sede, true);
        // El archivo no informa para qué localidades se cumple la función ni de dónde sale: quedan vacías.
        List<Cobertura> coberturas = funcion.stream().map(f -> new Cobertura(UUID.randomUUID(), principal, f, Set.of(),
                Optional.empty(), new Vigencia(Vigencia.Estado.POR_CONFIRMAR, Optional.empty()))).toList();
        return Optional.of(new Ficha(institucion, List.of(principal), lista(i.alias()), gestion, fuentes, revisada, datos,
                coberturas));
    }

    /**
     * El archivo nombra un servicio esencial y acá pasa a ser una función siempre visible. Si dos nombres distintos dieran
     * el mismo código, se unirían dos servicios sin que nadie lo decida: por eso se rechaza.
     */
    private Optional<Funcion> funcion(InstitucionJson i) {
        String campo = "servicioEsencial";
        Optional<String> nombre = texto(i.servicioEsencial());
        if (nombre.isEmpty()) {
            return Optional.empty();
        }
        String codigo = codigo(nombre.get());
        if (codigo.isEmpty()) {
            problema(i, campo, "no tiene letras ni números");
            return Optional.empty();
        }
        Funcion nueva = new Funcion(codigo, nombre.get(), true);
        Funcion anterior = funciones.putIfAbsent(codigo, nueva);
        if (anterior != null && !anterior.equals(nueva)) {
            problema(i, campo, "se escribe distinto que en otra institución: hay que unificar el nombre");
            return Optional.empty();
        }
        return Optional.of(nueva);
    }

    /** «Desarrollo social» pasa a «desarrollo-social». */
    private static String codigo(String nombre) {
        return Normalizer.normalize(nombre, Normalizer.Form.NFD).toLowerCase(Locale.ROOT)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
    }

    private List<Dato> datos(InstitucionJson i) {
        if (i.datos() == null) {
            problema(i, "datos", "falta");
            return List.of();
        }
        List<Dato> datos = new ArrayList<>();
        for (int n = 0; n < i.datos().size(); n++) {
            String donde = "datos[" + n + "]";
            DatoJson d = i.datos().get(n);
            if (d == null || vacio(d.valor())) {
                problema(i, donde + ".valor", "falta");
                continue;
            }
            Optional<Campo> campo = obligatoria(i, donde + ".campo", d.campo(), Campo::valueOf);
            Optional<Vigencia.Estado> estado = obligatoria(i, donde + ".vigencia.estado",
                    d.vigencia() == null ? null : d.vigencia().estado(), Vigencia.Estado::valueOf);
            Optional<Fecha> desde = d.vigencia() == null
                    ? Optional.empty() : fecha(i, donde + ".vigencia.desde", d.vigencia().desde());
            Optional<Fuente> fuente = d.fuente() == null
                    ? Optional.empty() : fuente(i, donde + ".fuente", d.fuente());
            if (campo.isPresent() && estado.isPresent()) {
                datos.add(new Dato(UUID.randomUUID(), campo.get(), d.valor(), fuente, new Vigencia(estado.get(), desde),
                        texto(d.aclaracion())));
            }
        }
        return datos;
    }

    /** Vacía si la fuente tiene algún problema. */
    private Optional<Fuente> fuente(InstitucionJson i, String donde, FuenteJson f) {
        if (f == null || vacio(f.nombre())) {
            problema(i, donde + ".nombre", "falta");
            return Optional.empty();
        }
        Optional<Fecha> fecha = fecha(i, donde + ".fecha", f.fecha());
        try {
            Optional<URI> enlace = f.enlace() == null ? Optional.empty() : Optional.of(new URI(f.enlace()));
            return Optional.of(new Fuente(f.nombre(), enlace, fecha));
        } catch (URISyntaxException | IllegalArgumentException e) {
            problema(i, donde + ".enlace", "no es una dirección http ni https válida");
            return Optional.empty();
        }
    }

    private Optional<Fecha> fecha(InstitucionJson i, String campo, String valor) {
        if (valor == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(new Fecha(valor));
        } catch (IllegalArgumentException e) {
            problema(i, campo, e.getMessage());
            return Optional.empty();
        }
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
                desconocido(i, "recurseros");
                return;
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
            problema(i, campo, "no está en la lista de localidades");
        }
        return localidad;
    }

    private <T> Optional<T> obligatoria(InstitucionJson i, String campo, String valor, Function<String, T> convertir) {
        if (valor == null) {
            problema(i, campo, "falta");
        }
        return opcion(i, campo, valor, convertir);
    }

    private <T> Optional<T> opcion(InstitucionJson i, String campo, String valor, Function<String, T> convertir) {
        if (valor == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(convertir.apply(valor));
        } catch (IllegalArgumentException e) {
            desconocido(i, campo);
            return Optional.empty();
        }
    }

    private void desconocido(InstitucionJson i, String campo) {
        problema(i, campo, "valor desconocido");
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
