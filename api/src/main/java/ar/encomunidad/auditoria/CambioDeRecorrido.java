package ar.encomunidad.auditoria;

import ar.encomunidad.cuentas.Rol;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué cuenta creó, publicó o retiró una versión de un recorrido. Quién la validó es otra cosa: un cargo del Programa, que
 * está en el recorrido.
 *
 * @param rol el que tenía la cuenta en ese momento
 */
public record CambioDeRecorrido(UUID id, UUID recorrido, Que que, UUID usuario, Rol rol, Instant fecha) {

    public enum Que { CREACION, PUBLICACION, RETIRO }

    public CambioDeRecorrido {
        Objects.requireNonNull(id);
        Objects.requireNonNull(recorrido);
        Objects.requireNonNull(que);
        Objects.requireNonNull(usuario);
        Objects.requireNonNull(rol);
        Objects.requireNonNull(fecha);
    }
}
