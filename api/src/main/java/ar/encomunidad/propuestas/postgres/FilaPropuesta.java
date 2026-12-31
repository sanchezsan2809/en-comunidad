package ar.encomunidad.propuestas.postgres;

import ar.encomunidad.directorio.Atributo;
import ar.encomunidad.directorio.Campo;
import ar.encomunidad.propuestas.EstadoDePropuesta;
import ar.encomunidad.propuestas.MotivoDeRechazo;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

/** Una sola tabla para todos los contenidos: cada clase usa sus columnas, y la base comprueba que sean esas. */
@Entity(name = "FilaPropuesta")
@Table(name = "propuesta")
class FilaPropuesta {

    enum Clase { ALTA, DATO, ATRIBUTO, AVISO, COBERTURA }

    @Id
    UUID id;
    UUID autor;
    Instant creada;
    @Enumerated(EnumType.STRING)
    EstadoDePropuesta estado;
    long version;
    @Enumerated(EnumType.STRING)
    Clase clase;
    UUID institucion;
    @Enumerated(EnumType.STRING)
    Campo campo;
    @Enumerated(EnumType.STRING)
    Atributo atributo;
    UUID dato;
    String valor;
    @Column(name = "valor_visto")
    String valorVisto;
    String nombre;
    String localidad;
    String tipo;
    String direccion;
    String funcion;
    /** Vacías si el territorio no está informado, {@code null} si no hay una función. */
    String[] localidades;
    Boolean retira;
    @Column(name = "fuente_nombre")
    String fuenteNombre;
    @Column(name = "fuente_enlace")
    String fuenteEnlace;
    @Column(name = "fuente_fecha")
    String fuenteFecha;
    String pedido;
    String respuesta;
    @Column(name = "resuelta_por")
    UUID resueltaPor;
    Instant resuelta;
    @Enumerated(EnumType.STRING)
    MotivoDeRechazo motivo;

    /** Los de un alta. Se leen con una consulta para todas las propuestas, no una por cada una. */
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "propuesta_dato", joinColumns = @JoinColumn(name = "propuesta"))
    @MapKeyColumn(name = "campo")
    @MapKeyEnumerated(EnumType.STRING)
    @Column(name = "valor")
    Map<Campo, String> datos = new HashMap<>();
}
