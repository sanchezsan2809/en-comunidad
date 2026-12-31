package ar.encomunidad.directorio.archivo;

import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Perimetro;
import ar.encomunidad.directorio.Recursero;
import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Localidad;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import tools.jackson.databind.json.JsonMapper;

/** Directorio en memoria leído de un JSON al arrancar. Si el archivo tiene un error, no se construye. */
public final class DirectorioEnArchivo implements Directorio {

    private static final String CLASSPATH = "classpath:";

    /** Un campo que no se espera (por ejemplo, un teléfono) es un error: no se ignora. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private final Map<String, Ficha> fichas;
    private final List<Localidad> localidades;
    private final Map<Localidad, Perimetro> perimetros;
    private final List<Recursero> recurseros;

    DirectorioEnArchivo(List<Ficha> fichas, List<Localidad> localidades, Map<Localidad, Perimetro> perimetros,
            List<Recursero> recurseros) {
        this.fichas = fichas.stream().collect(Collectors.toMap(f -> f.institucion().id(), f -> f,
                (a, b) -> {
                    throw new IllegalArgumentException("Id repetido: " + a.institucion().id());
                }, LinkedHashMap::new));
        this.localidades = List.copyOf(localidades);
        this.perimetros = Map.copyOf(perimetros);
        this.recurseros = List.copyOf(recurseros);
    }

    /**
     * @param ruta ruta de un archivo, o {@code classpath:} seguido de un recurso incluido en la aplicación
     * @throws DirectorioInvalidoException si no se puede leer o si algún dato no es válido
     */
    public static DirectorioEnArchivo leer(String ruta) {
        try (InputStream entrada = abrir(ruta)) {
            ArchivoJson archivo = JSON.readValue(entrada, ArchivoJson.class);
            return new ValidadorDeArchivo(ruta).validar(archivo);
        } catch (NoSuchFileException | FileNotFoundException e) {
            throw new DirectorioInvalidoException(ruta, List.of("el archivo no existe"));
        } catch (JacksonException e) {
            throw new DirectorioInvalidoException(ruta, List.of(describir(e)));
        } catch (IOException e) {
            throw new DirectorioInvalidoException(ruta, List.of("el archivo no se puede leer"));
        }
    }

    private static InputStream abrir(String ruta) throws IOException {
        return ruta.startsWith(CLASSPATH)
                ? new ClassPathResource(ruta.substring(CLASSPATH.length())).getInputStream()
                : Files.newInputStream(Path.of(ruta));
    }

    /** No usa el mensaje de Jackson: puede citar el contenido del archivo. */
    private static String describir(JacksonException e) {
        String linea = e.getLocation() == null ? "" : " (línea " + e.getLocation().getLineNr() + ")";
        if (e instanceof UnrecognizedPropertyException desconocido) {
            return "campo desconocido \"" + desconocido.getPropertyName() + "\"" + linea;
        }
        return (e instanceof DatabindException ? "un campo no tiene el tipo esperado" : "no es un JSON válido") + linea;
    }

    @Override
    public List<Ficha> fichas() {
        return List.copyOf(fichas.values());
    }

    @Override
    public Optional<Ficha> porId(String id) {
        return Optional.ofNullable(fichas.get(id));
    }

    @Override
    public List<Localidad> localidades() {
        return localidades;
    }

    @Override
    public Optional<Perimetro> perimetro(Localidad localidad) {
        return Optional.ofNullable(perimetros.get(localidad));
    }

    @Override
    public List<Recursero> recurseros() {
        return recurseros;
    }

    /** El archivo no trae un catálogo: son las que cumple alguien. */
    @Override
    public List<Funcion> funciones() {
        return fichas.values().stream().flatMap(f -> f.institucion().funciones().stream()).distinct()
                .sorted(Comparator.comparing(Funcion::nombre)).toList();
    }

    /** El archivo no los informa: están en la base. */
    @Override
    public Optional<Funcion> respaldo(Funcion funcion) {
        return Optional.empty();
    }
}
