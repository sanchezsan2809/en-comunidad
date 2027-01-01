package ar.encomunidad.recorridos;

import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.red.Funcion;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * El contenido de un borrador como lo escribió una persona, sin revisar: todo puede ser null. Los errores dicen en qué paso
 * están y no citan lo escrito.
 *
 * @param pasos en su orden
 */
public record ContenidoEscrito(FuenteEscrita fuente, List<PasoEscrito> pasos, List<CuidadoEscrito> cuidados) {

    static final int CORTO = 200;
    static final int LARGO = 500;
    private static final int MAXIMO = 50;
    private static final Pattern ESPACIOS = Pattern.compile("\\s+");

    public record FuenteEscrita(String nombre, String enlace, String fecha) {
    }

    /**
     * @param clave   la del paso en el borrador, o null si es nuevo
     * @param destino código de la función
     */
    public record PasoEscrito(UUID clave, String accion, Integer pagina, Condicion condicion, String destino, List<String> tenerAMano) {
    }

    public record CuidadoEscrito(String texto, Integer pagina) {
    }

    Recorrido en(Recorrido borrador, Map<String, Funcion> funciones) {
        List<Paso> losPasos = new ArrayList<>();
        for (PasoEscrito p : lista(pasos, "pasos")) {
            int orden = losPasos.size() + 1;
            String donde = "Paso " + orden + ": ";
            if (p == null) {
                throw RecorridoRechazado.invalido(donde + "falta completarlo.");
            }
            Optional<Funcion> funcion = Optional.ofNullable(p.destino()).filter(d -> !d.isBlank()).map(codigo -> {
                if (!funciones.containsKey(codigo)) {
                    throw RecorridoRechazado.invalido(donde + "la función elegida no está en el catálogo.");
                }
                return funciones.get(codigo);
            });
            losPasos.add(new Paso(p.clave() == null ? UUID.randomUUID() : p.clave(), orden,
                    texto(donde, "la acción", p.accion(), LARGO), pagina(donde, p.pagina()),
                    p.condicion() == null ? Condicion.SIEMPRE : p.condicion(), funcion,
                    lista(p.tenerAMano(), "renglones para tener a mano").stream()
                            .map(t -> texto(donde, "qué tener a mano", t, CORTO)).toList()));
        }
        if (losPasos.isEmpty()) {
            throw RecorridoRechazado.invalido("Un recorrido tiene al menos un paso.");
        }
        if (losPasos.stream().map(Paso::clave).distinct().count() < losPasos.size()) {
            throw RecorridoRechazado.invalido("Hay un paso repetido.");
        }
        List<Cuidado> losCuidados = new ArrayList<>();
        for (CuidadoEscrito c : lista(cuidados, "cuidados")) {
            String donde = "Cuidado " + (losCuidados.size() + 1) + ": ";
            if (c == null) {
                throw RecorridoRechazado.invalido(donde + "falta completarlo.");
            }
            losCuidados.add(new Cuidado(texto(donde, "el texto", c.texto(), LARGO), pagina(donde, c.pagina())));
        }
        return borrador.editar(laFuente(), losPasos, losCuidados);
    }

    private Fuente laFuente() {
        String donde = "Fuente: ";
        if (fuente == null) {
            throw RecorridoRechazado.invalido(donde + "falta el nombre.");
        }
        String nombre = texto(donde, "el nombre", fuente.nombre(), LARGO);
        Optional<Fecha> fecha = opcional(fuente.fecha()).map(f -> {
            try {
                return new Fecha(f);
            } catch (IllegalArgumentException e) {
                throw RecorridoRechazado.invalido(donde + "la fecha tiene que ser un año o un día que exista.");
            }
        });
        try {
            return new Fuente(nombre, opcional(fuente.enlace()).map(URI::create), fecha);
        } catch (IllegalArgumentException e) {
            throw RecorridoRechazado.invalido(donde + "el enlace tiene que empezar con http:// o https://.");
        }
    }

    static String texto(String donde, String nombre, String escrito, int maximo) {
        String texto = escrito == null ? "" : ESPACIOS.matcher(escrito).replaceAll(" ").strip();
        if (texto.isEmpty()) {
            throw RecorridoRechazado.invalido(donde + "falta " + nombre + ".");
        }
        if (texto.length() > maximo) {
            throw RecorridoRechazado.invalido(donde + "es demasiado largo " + nombre + ": hasta " + maximo + " caracteres.");
        }
        if (texto.chars().anyMatch(Character::isISOControl)) {
            throw RecorridoRechazado.invalido(donde + "hay signos que no se pueden guardar en " + nombre + ".");
        }
        return texto;
    }

    private static int pagina(String donde, Integer pagina) {
        if (pagina == null || pagina < 1 || pagina > 9999) {
            throw RecorridoRechazado.invalido(donde + "falta la página de la guía, entre 1 y 9999.");
        }
        return pagina;
    }

    private static Optional<String> opcional(String escrito) {
        return Optional.ofNullable(escrito).map(String::strip).filter(t -> !t.isEmpty());
    }

    private static <T> List<T> lista(List<T> escritos, String cuales) {
        if (escritos == null) {
            return List.of();
        }
        if (escritos.size() > MAXIMO) {
            throw RecorridoRechazado.invalido("Son demasiados " + cuales + ": hasta " + MAXIMO + ".");
        }
        return escritos;
    }

    /** Spring escribe el cuerpo en el registro si se sube su nivel de detalle. */
    @Override
    public String toString() {
        return "ContenidoEscrito";
    }
}
