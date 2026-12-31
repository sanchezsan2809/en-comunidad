package ar.encomunidad.propuestas;

import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Gestion;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.propuestas.Contenido.Alta;
import ar.encomunidad.propuestas.Contenido.AvisoDeDato;
import ar.encomunidad.propuestas.Contenido.Borrado;
import ar.encomunidad.propuestas.Contenido.CambioDeCobertura;
import ar.encomunidad.propuestas.Contenido.CorreccionDeAtributo;
import ar.encomunidad.propuestas.Contenido.CorreccionDeDato;
import ar.encomunidad.propuestas.PropuestaRechazada.Motivo;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.TipoInstitucion;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

/** Recibe propuestas y respuestas. Lee el directorio para comprobar lo que señalan, y nunca lo modifica. */
public final class EnvioDePropuestas {

    private final Directorio directorio;
    private final Propuestas propuestas;
    private final Clock reloj;

    /** @param reloj con la zona horaria de Pilar, para saber qué día es */
    public EnvioDePropuestas(Directorio directorio, Propuestas propuestas, Clock reloj) {
        this.directorio = directorio;
        this.propuestas = propuestas;
        this.reloj = reloj;
    }

    public LocalDate hoy() {
        return LocalDate.now(reloj);
    }

    /** @param fuente se ignora en un aviso: la fuente es el propio aviso */
    public Propuesta enviar(UUID autor, Optional<UUID> institucion, Contenido contenido, Optional<Fuente> fuente) {
        Optional<Ficha> ficha = comprobar(institucion, contenido);
        Optional<String> visto = switch (contenido) {
            case CorreccionDeAtributo c -> c.atributo().de(ficha.orElseThrow());
            case CambioDeCobertura c -> c.actual(ficha.orElseThrow()).map(Cobertura::descripcion);
            default -> Optional.empty();
        };
        Fuente respaldo = contenido instanceof AvisoDeDato ? Respaldo.aviso(hoy()) : obligatoria(fuente);
        // PostgreSQL guarda microsegundos.
        Propuesta nueva = new Propuesta(UUID.randomUUID(), autor, reloj.instant().truncatedTo(ChronoUnit.MICROS),
                EstadoDePropuesta.PENDIENTE, 0, institucion, contenido, visto, Optional.of(respaldo), Optional.empty(),
                Optional.empty(), Optional.empty());
        propuestas.agregar(nueva);
        return nueva;
    }

    public Propuesta responder(UUID id, UUID autor, Contenido contenido, Optional<Fuente> fuente, Optional<String> respuesta) {
        Propuesta propuesta = propuestas.porId(id).filter(p -> p.autor().equals(autor)).orElseThrow(EnvioDePropuestas::inexistente);
        Fuente respaldo = contenido instanceof AvisoDeDato ? propuesta.fuente().orElseThrow() : obligatoria(fuente);
        Propuesta completa = propuesta.completar(contenido, respaldo, respuesta);
        comprobar(propuesta.institucion(), contenido);
        propuestas.actualizar(completa);
        return completa;
    }

    public static PropuestaRechazada inexistente() {
        return new PropuestaRechazada(Motivo.INEXISTENTE, "Esa propuesta no existe.");
    }

    private Optional<Ficha> comprobar(Optional<UUID> institucion, Contenido contenido) {
        if (contenido instanceof Alta alta) {
            if (institucion.isPresent()) {
                throw PropuestaRechazada.invalida("Un alta no lleva una institución existente.");
            }
            existe(alta.localidad());
            existe(alta.tipo());
            alta.cobertura().ifPresent(this::existe);
            return Optional.empty();
        }
        Ficha ficha = institucion.flatMap(id -> directorio.porId(id.toString()))
                .orElseThrow(() -> PropuestaRechazada.invalida("La institución no está en el directorio."));
        switch (contenido) {
            case CorreccionDeDato c -> comprobar(c, ficha);
            case CorreccionDeAtributo c -> comprobar(c, ficha);
            case AvisoDeDato aviso -> vigente(aviso.dato(), ficha);
            case CambioDeCobertura c -> comprobar(c, ficha);
            case Alta alta -> throw new IllegalStateException();
            case Borrado borrado -> throw new IllegalStateException();
        }
        return Optional.of(ficha);
    }

    private static void comprobar(CorreccionDeDato c, Ficha ficha) {
        if (c.reemplazaA().map(id -> vigente(id, ficha)).filter(d -> d.campo() != c.campo()).isPresent()) {
            throw PropuestaRechazada.invalida("El dato que se reemplaza es de otra clase.");
        }
        if (ficha.datos().stream().anyMatch(d -> d.campo() == c.campo() && d.valor().equals(c.valor()) && estaVigente(d))) {
            throw PropuestaRechazada.invalida("La ficha ya tiene ese valor.");
        }
    }

    private void comprobar(CorreccionDeAtributo c, Ficha ficha) {
        switch (c.atributo()) {
            case TIPO -> existe(new TipoInstitucion(c.valor()));
            case LOCALIDAD -> existe(new Localidad(c.valor()));
            case GESTION -> {
                if (Arrays.stream(Gestion.values()).noneMatch(g -> g.name().equals(c.valor()))) {
                    throw PropuestaRechazada.invalida("Elegí la gestión de la lista.");
                }
            }
            case NOMBRE -> { }
        }
        if (c.atributo().de(ficha).equals(Optional.of(c.valor()))) {
            throw PropuestaRechazada.invalida("La ficha ya tiene ese valor.");
        }
    }

    private void comprobar(CambioDeCobertura c, Ficha ficha) {
        existe(c);
        Optional<Cobertura> actual = c.actual(ficha);
        if (c.retira() && actual.isEmpty()) {
            throw PropuestaRechazada.invalida("La ficha no dice que cumpla esa función.");
        }
        if (!c.retira() && actual.map(Cobertura::localidades).equals(Optional.of(c.localidades()))) {
            throw PropuestaRechazada.invalida("La ficha ya tiene esa función con ese territorio.");
        }
    }

    private static Dato vigente(UUID id, Ficha ficha) {
        Dato dato = ficha.datos().stream().filter(d -> d.id().equals(id)).findFirst()
                .orElseThrow(() -> PropuestaRechazada.invalida("Ese dato no es de esta institución."));
        if (!estaVigente(dato)) {
            throw new PropuestaRechazada(Motivo.DATO_MODIFICADO, "Ese dato ya no está vigente. Volvé a abrir la ficha.");
        }
        return dato;
    }

    private static boolean estaVigente(Dato dato) {
        return dato.vigencia().estado() != Vigencia.Estado.DESCARTADO;
    }

    private void existe(CambioDeCobertura c) {
        if (directorio.funciones().stream().noneMatch(f -> f.codigo().equals(c.funcion()))) {
            throw PropuestaRechazada.invalida("Elegí la función de la lista.");
        }
        if (!directorio.localidades().containsAll(c.localidades())) {
            throw PropuestaRechazada.invalida("Elegí las localidades de la lista.");
        }
    }

    private void existe(Localidad localidad) {
        if (!directorio.localidades().contains(localidad)) {
            throw PropuestaRechazada.invalida("Elegí la localidad de la lista.");
        }
    }

    private void existe(TipoInstitucion tipo) {
        if (directorio.fichas().stream().noneMatch(f -> f.institucion().tipo().equals(tipo))) {
            throw PropuestaRechazada.invalida("Elegí el tipo de la lista.");
        }
    }

    private static Fuente obligatoria(Optional<Fuente> fuente) {
        return fuente.orElseThrow(() -> PropuestaRechazada.invalida("Falta la fuente."));
    }
}
