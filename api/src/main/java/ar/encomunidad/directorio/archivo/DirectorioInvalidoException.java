package ar.encomunidad.directorio.archivo;

import java.util.List;

/** El archivo del directorio no se puede usar. Lleva todos los problemas encontrados, no solo el primero. */
public class DirectorioInvalidoException extends RuntimeException {

    private final List<String> problemas;

    public DirectorioInvalidoException(String ruta, List<String> problemas) {
        super("El directorio \"" + ruta + "\" no es válido:\n- " + String.join("\n- ", problemas));
        this.problemas = List.copyOf(problemas);
    }

    public List<String> problemas() {
        return problemas;
    }
}
