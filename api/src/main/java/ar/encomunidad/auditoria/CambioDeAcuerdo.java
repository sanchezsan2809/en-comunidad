package ar.encomunidad.auditoria;

import ar.encomunidad.cuentas.Rol;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Algo que pasó con un acuerdo entre instituciones. No se edita ni se borra, así que no copia nada de lo escrito: si alguien
 * cargó datos de una persona, se tienen que poder borrar (ADR 14).
 *
 * @param version     la que se propuso, se aceptó o se rechazó
 * @param institucion en nombre de cuál se hizo. Vacía si no fue en nombre de una
 * @param constancia  si se hizo con una, su id
 * @param rol         el que tenía la cuenta en ese momento
 */
public record CambioDeAcuerdo(UUID id, UUID acuerdo, Que que, Optional<Integer> version, Optional<UUID> institucion,
        Optional<UUID> constancia, UUID usuario, Rol rol, Instant fecha) {

    public enum Que { CARGA, VERSION, CONFORMIDAD, RATIFICACION, RECHAZO, CONTACTO, BAJA, BORRADO }

    public CambioDeAcuerdo {
        Objects.requireNonNull(id);
        Objects.requireNonNull(acuerdo);
        Objects.requireNonNull(que);
        Objects.requireNonNull(version);
        Objects.requireNonNull(institucion);
        Objects.requireNonNull(constancia);
        Objects.requireNonNull(usuario);
        Objects.requireNonNull(rol);
        Objects.requireNonNull(fecha);
    }
}
