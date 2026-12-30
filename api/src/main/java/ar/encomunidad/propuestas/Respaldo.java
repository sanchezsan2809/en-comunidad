package ar.encomunidad.propuestas;

import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Fuente;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDate;
import java.util.Optional;

/** De dónde sale una propuesta. Siempre hay una fuente, y nunca dice con quién se habló. */
public final class Respaldo {

    static final String CONFIRMACION = "Confirmación de la institución";
    static final String AVISO = "Aviso de una persona usuaria";

    private Respaldo() {
    }

    public static Fuente documento(String nombre, Optional<String> enlace, Optional<String> fecha, LocalDate hoy) {
        return new Fuente(Texto.corto("el nombre del documento", nombre),
                enlace.filter(e -> !e.isBlank()).map(e -> enlace(Texto.largo("el enlace", e))),
                fecha.filter(f -> !f.isBlank()).map(f -> fecha(f, hoy)));
    }

    public static Fuente confirmacion(Optional<String> fecha, LocalDate hoy) {
        Fecha dia = fecha.filter(f -> !f.isBlank()).map(f -> fecha(f, hoy)).filter(f -> f.iso().length() > 4)
                .orElseThrow(() -> PropuestaRechazada.invalida("Falta el día en que lo confirmó la institución."));
        return new Fuente(CONFIRMACION, Optional.empty(), Optional.of(dia));
    }

    static Fuente aviso(LocalDate hoy) {
        return new Fuente(AVISO, Optional.empty(), Optional.of(new Fecha(hoy.toString())));
    }

    private static URI enlace(String escrito) {
        try {
            URI enlace = new URI(escrito);
            // Fuente comprueba que sea http o https.
            new Fuente(AVISO, Optional.of(enlace), Optional.empty());
            return enlace;
        } catch (URISyntaxException | IllegalArgumentException e) {
            throw PropuestaRechazada.invalida("El enlace tiene que empezar con http:// o https://.");
        }
    }

    private static Fecha fecha(String escrita, LocalDate hoy) {
        Fecha fecha;
        try {
            fecha = new Fecha(escrita.strip());
        } catch (IllegalArgumentException e) {
            throw PropuestaRechazada.invalida("La fecha tiene que ser un año o un día que exista.");
        }
        // Un año se compara con el año; un día, con el día.
        if (fecha.iso().compareTo(hoy.toString().substring(0, fecha.iso().length())) > 0) {
            throw PropuestaRechazada.invalida("La fecha todavía no llegó.");
        }
        return fecha;
    }
}
