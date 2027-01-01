package ar.encomunidad.recorridos.postgres;

import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.recorridos.Edad;
import ar.encomunidad.recorridos.EstadoDeRecorrido;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

/** Una clase por tabla, con claves en lugar de relaciones, como en el directorio. No salen de este paquete. */
final class Filas {

    private Filas() {
    }

    @Entity(name = "FilaSituacion")
    @Table(name = "situacion")
    static class FilaSituacion {
        @Id
        String codigo;
        String nombre;
        String aclaracion;
    }

    @Entity(name = "FilaRecorrido")
    @Table(name = "recorrido")
    static class FilaRecorrido {
        @Id
        UUID id;
        String situacion;
        int version;
        @Enumerated(EnumType.STRING)
        EstadoDeRecorrido estado;
        @Column(name = "fuente_nombre")
        String fuenteNombre;
        @Column(name = "fuente_enlace")
        String fuenteEnlace;
        @Column(name = "fuente_fecha")
        String fuenteFecha;
        @Column(name = "validado_por")
        String validadoPor;
        LocalDate validado;
        int edicion;
    }

    @Entity(name = "FilaPaso")
    @Table(name = "paso")
    static class FilaPaso {
        @Id
        UUID id;
        UUID recorrido;
        UUID clave;
        int orden;
        String accion;
        int pagina;
        @Enumerated(EnumType.STRING)
        Edad edad;
        @Enumerated(EnumType.STRING)
        Gestion gestion;
        @Column(name = "con_equipo_de_orientacion")
        Boolean conEquipoDeOrientacion;
        String destino;
    }

    @Embeddable
    record ClaveDeTenerAMano(UUID paso, int orden) {
    }

    @Entity(name = "FilaTenerAMano")
    @Table(name = "paso_tener_a_mano")
    static class FilaTenerAMano {
        @EmbeddedId
        ClaveDeTenerAMano clave;
        String texto;
    }

    @Embeddable
    record ClaveDeCuidado(UUID recorrido, int orden) {
    }

    @Entity(name = "FilaCuidado")
    @Table(name = "recorrido_cuidado")
    static class FilaCuidado {
        @EmbeddedId
        ClaveDeCuidado clave;
        String texto;
        int pagina;
    }
}
