package ar.encomunidad.red;

/** Sin límite territorial. */
public record TodoElPartido() implements Alcance {

    @Override
    public boolean incluye(Institucion candidata) {
        return true;
    }
}
