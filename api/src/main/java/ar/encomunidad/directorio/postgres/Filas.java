package ar.encomunidad.directorio.postgres;

import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.directorio.Precision;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.red.Necesidad;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Entidades de persistencia: una clase por tabla, con los mismos nombres. No salen de este paquete.
 *
 * <p>Las relaciones son claves y no objetos. Así cada tabla se lee con una sola consulta y nada se carga por detrás.
 */
final class Filas {

    private Filas() {
    }

    @Entity(name = "FilaLocalidad")
    @Table(name = "localidad")
    static class FilaLocalidad {
        @Id
        String nombre;
        String perimetro;
    }

    @Entity(name = "FilaTipo")
    @Table(name = "tipo")
    static class FilaTipo {
        @Id
        String nombre;
    }

    @Entity(name = "FilaRecursero")
    @Table(name = "recursero")
    static class FilaRecursero {
        @Id
        String clave;
        String nombre;
        Integer anio;
        int orden;
    }

    @Entity(name = "FilaFuncion")
    @Table(name = "funcion")
    static class FilaFuncion {
        @Id
        String codigo;
        String nombre;
        boolean siempreVisible;
        boolean distrital;
        String respaldo;
    }

    @Entity(name = "FilaFuente")
    @Table(name = "fuente")
    static class FilaFuente {
        @Id
        UUID id;
        String nombre;
        String enlace;
        String fecha;
    }

    @Entity(name = "FilaInstitucion")
    @Table(name = "institucion")
    static class FilaInstitucion {
        @Id
        UUID id;
        String numeroMvp;
        String nombre;
        String tipo;
        @Enumerated(EnumType.STRING)
        Gestion gestion;
        String revisada;
    }

    @Embeddable
    record Posicion(UUID institucion, int orden) {
    }

    @Entity(name = "FilaAlias")
    @Table(name = "institucion_alias")
    static class FilaAlias {
        @EmbeddedId
        Posicion clave;
        String alias;
    }

    @Entity(name = "FilaFuenteDeInstitucion")
    @Table(name = "institucion_fuente")
    static class FilaFuenteDeInstitucion {
        @EmbeddedId
        Posicion clave;
        UUID fuente;
    }

    @Embeddable
    record ClaveDeNecesidad(UUID institucion, @Enumerated(EnumType.STRING) Necesidad necesidad) {
    }

    @Entity(name = "FilaNecesidad")
    @Table(name = "institucion_necesidad")
    static class FilaNecesidad {
        @EmbeddedId
        ClaveDeNecesidad clave;
    }

    @Embeddable
    record ClaveDeRecursero(UUID institucion, String recursero) {
    }

    @Entity(name = "FilaRecurseroDeInstitucion")
    @Table(name = "institucion_recursero")
    static class FilaRecurseroDeInstitucion {
        @EmbeddedId
        ClaveDeRecursero clave;
    }

    @Embeddable
    record ClaveDeAsignacion(UUID institucion, String recursero, String localidad) {
    }

    @Entity(name = "FilaAsignacion")
    @Table(name = "institucion_recursero_localidad")
    static class FilaAsignacion {
        @EmbeddedId
        ClaveDeAsignacion clave;
    }

    @Entity(name = "FilaSede")
    @Table(name = "sede")
    static class FilaSede {
        @Id
        UUID id;
        String localidad;
        String direccion;
        Double latitud;
        Double longitud;
        @Enumerated(EnumType.STRING)
        @Column(name = "precision_del_punto")
        Precision precision;
    }

    @Entity(name = "FilaAtencion")
    @Table(name = "atencion")
    static class FilaAtencion {
        @Id
        UUID id;
        UUID institucion;
        UUID sede;
        boolean principal;
    }

    @Entity(name = "FilaDato")
    @Table(name = "dato")
    static class FilaDato {
        @Id
        UUID id;
        /** Lo numera la base al insertar. */
        @Column(insertable = false, updatable = false)
        Long orden;
        UUID institucion;
        @Enumerated(EnumType.STRING)
        Campo campo;
        String valor;
        UUID fuente;
        @Enumerated(EnumType.STRING)
        Vigencia.Estado vigencia;
        String vigenciaDesde;
        String aclaracion;
    }

    @Entity(name = "FilaCobertura")
    @Table(name = "cobertura")
    static class FilaCobertura {
        @Id
        UUID id;
        UUID atencion;
        String funcion;
        UUID fuente;
        @Enumerated(EnumType.STRING)
        Vigencia.Estado vigencia;
        String vigenciaDesde;
    }

    @Embeddable
    record ClaveDeTerritorio(UUID cobertura, String localidad) {
    }

    @Entity(name = "FilaTerritorio")
    @Table(name = "cobertura_localidad")
    static class FilaTerritorio {
        @EmbeddedId
        ClaveDeTerritorio clave;
    }
}
