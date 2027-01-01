package ar.encomunidad.recorridos.postgres;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.BaseDePrueba;
import ar.encomunidad.EnComunidadApplication;
import ar.encomunidad.recorridos.EstadoDeRecorrido;
import ar.encomunidad.recorridos.Paso;
import ar.encomunidad.recorridos.Recorrido;
import ar.encomunidad.recorridos.Recorridos;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;

/** Levanta la aplicación varias veces sobre la misma base, como cuando se actualiza. */
class CargaDeRecorridosTest {

    private static final Path INCLUIDO = Path.of("src/main/resources/recorridos/consumo-problematico.json");

    private final BaseDePrueba.Conexion conexion = BaseDePrueba.nueva();

    @TempDir
    private Path carpeta;

    @Test
    @DisplayName("Carga los recorridos incluidos como borrador, una sola vez, sin pisar lo que haya")
    void cargaRepetida() throws IOException, SQLException {
        List<Recorrido> primera = levantarYLeer("classpath:recorridos/*.json");
        Recorrido consumo = primera.getFirst();
        assertEquals(1, primera.size());
        assertEquals(EstadoDeRecorrido.BORRADOR, consumo.estado());
        assertEquals(List.of(199, 56, 58, 199, 56, 57, 56, 200, 59, 200), consumo.pasos().stream().map(Paso::pagina).toList());
        assertEquals(5, consumo.pasos().stream().filter(p -> p.destino().isPresent()).count());
        assertEquals("Con quién cuenta", consumo.pasos().get(7).tenerAMano().getLast());
        assertEquals(List.of(192, 201, 203, 203), consumo.cuidados().stream().map(c -> c.pagina()).toList());

        // Un cambio en la base se respeta, aunque el archivo diga otra cosa.
        try (Connection c = conexion.abrir()) {
            c.createStatement().execute("update paso set accion = 'Corregido en la base' where orden = 1");
        }
        List<Recorrido> segunda = levantarYLeer("classpath:recorridos/*.json");
        assertEquals(1, segunda.size());
        assertEquals("Corregido en la base", segunda.getFirst().pasos().getFirst().accion());

        // Otra versión del archivo no se suma: el número podría ser el de una que se creó en la web. Una situación nueva, sí.
        String nueva = guardar(Files.readString(INCLUIDO).replace("\"version\": 1", "\"version\": 2"));
        assertEquals(segunda, levantarYLeer(nueva));
        String otra = guardar(Files.readString(INCLUIDO).replace("\"consumo-problematico\"", "\"otra-ficticia\""));
        assertEquals(List.of("consumo-problematico 1", "otra-ficticia 1"), levantarYLeer(otra).stream()
                .map(r -> r.situacion().codigo() + " " + r.version()).toList());
    }

    @ParameterizedTest(name = "{2}")
    @CsvSource(delimiter = '|', value = {
            "\"edad\"               | \"edda\"           | edda",
            "\"servicio-local\"     | \"servicio-otro\"  | servicio-otro",
            "\"pagina\": 59         | \"pagina\": 0      | página"})
    @DisplayName("Con un archivo mal escrito no arranca, y dice cuál es")
    @ExtendWith(OutputCaptureExtension.class)
    void archivoInvalido(String texto, String otro, String problema, CapturedOutput salida) throws IOException {
        String ruta = guardar(Files.readString(INCLUIDO).replace(texto, otro));
        assertThrows(RecorridoInvalido.class, () -> levantarYLeer(ruta));
        assertTrue(salida.getAll().contains("El recorrido \"prueba.json\" no es válido"));
        assertTrue(salida.getAll().contains(problema));
    }

    private List<Recorrido> levantarYLeer(String ruta) {
        try (ConfigurableApplicationContext api = new SpringApplicationBuilder(EnComunidadApplication.class).run(
                conexion.argumentos("--server.port=0", "--encomunidad.directorio.ruta=classpath:directorio-demo.json",
                        "--encomunidad.recorridos.ruta=" + ruta))) {
            return api.getBean(Recorridos.class).todos();
        }
    }

    private String guardar(String contenido) throws IOException {
        return Files.writeString(carpeta.resolve("prueba.json"), contenido).toUri().toString();
    }
}
