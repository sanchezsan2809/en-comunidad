package ar.encomunidad.recorridos.postgres;

import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.recorridos.Recorrido;
import ar.encomunidad.red.Funcion;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Suma las situaciones que trae la aplicación, con un primer borrador. A diferencia del directorio, corre en cada arranque:
 * una situación nueva tiene que llegar también a una base en uso. Las que ya están se mantienen en la web (ADR 15).
 */
@Component
class CargaDeRecorridos implements SmartInitializingSingleton {

    private static final Logger LOG = LoggerFactory.getLogger(CargaDeRecorridos.class);

    /** Un campo mal escrito, como una condición, cambiaría a quién se le muestra un paso: es un error. */
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private final RecorridosEnPostgres recorridos;
    private final Directorio directorio;
    private final TransactionTemplate transaccion;
    private final Resource[] archivos;

    CargaDeRecorridos(RecorridosEnPostgres recorridos, Directorio directorio, TransactionTemplate transaccion,
            @Value("${encomunidad.recorridos.ruta}") Resource[] archivos) {
        this.recorridos = recorridos;
        this.directorio = directorio;
        this.transaccion = transaccion;
        this.archivos = archivos;
    }

    @Override
    public void afterSingletonsInstantiated() {
        Map<String, Funcion> funciones = directorio.funciones().stream()
                .collect(Collectors.toMap(Funcion::codigo, Function.identity()));
        List<Recorrido> leidos = Stream.of(archivos).map(a -> leer(a, funciones)).toList();
        Long nuevos = transaccion.execute(estado -> leidos.stream().filter(recorridos::agregarSiFalta).count());
        LOG.info("Recorridos nuevos, como borrador: {}", nuevos);
    }

    private static Recorrido leer(Resource archivo, Map<String, Funcion> funciones) {
        try (InputStream entrada = archivo.getInputStream()) {
            return JSON.readValue(entrada, RecorridoJson.class).aRecorrido(funciones);
        } catch (JacksonException | IllegalArgumentException | NullPointerException e) {
            throw new RecorridoInvalido(archivo.getFilename(), e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
