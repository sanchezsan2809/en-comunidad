package ar.encomunidad.cuentas.postgres;

import ar.encomunidad.cuentas.Rol;
import ar.encomunidad.cuentas.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Optional;
import java.util.UUID;

@Entity(name = "FilaUsuario")
@Table(name = "usuario")
class FilaUsuario {

    @Id
    UUID id;
    String correo;
    /** El hash. */
    String clave;
    @Column(name = "clave_temporal")
    boolean claveTemporal;
    @Enumerated(EnumType.STRING)
    Rol rol;
    boolean activo;
    UUID institucion;

    Usuario aUsuario() {
        return new Usuario(id, correo, rol, activo, claveTemporal, Optional.ofNullable(institucion));
    }
}
