package ar.encomunidad.propuestas;

import ar.encomunidad.auditoria.Cambio;
import ar.encomunidad.auditoria.Historial;
import ar.encomunidad.cuentas.Usuario;
import ar.encomunidad.directorio.Atencion;
import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Dato;
import ar.encomunidad.directorio.EdicionDelDirectorio;
import ar.encomunidad.directorio.Fecha;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Sede;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.propuestas.Contenido.Alta;
import ar.encomunidad.propuestas.Contenido.AvisoDeDato;
import ar.encomunidad.propuestas.Contenido.Borrado;
import ar.encomunidad.propuestas.Contenido.CambioDeCobertura;
import ar.encomunidad.propuestas.Contenido.CorreccionDeAtributo;
import ar.encomunidad.propuestas.Contenido.CorreccionDeDato;
import ar.encomunidad.propuestas.PropuestaRechazada.Motivo;
import ar.encomunidad.red.Institucion;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Resuelve propuestas. Aprobar cambia el estado, el directorio y el historial en una sola transacción.
 *
 * <p>Se bloquea primero la propuesta y después la institución, siempre en ese orden. Así se resuelve una sola vez, y dos
 * propuestas sobre el mismo dato se publican de a una.
 */
public final class RevisionDePropuestas {

    private final Propuestas propuestas;
    private final EdicionDelDirectorio directorio;
    private final Historial historial;
    private final Transaccion transaccion;
    private final Clock reloj;

    /** @param reloj con la zona horaria de Pilar, para saber qué día es */
    public RevisionDePropuestas(Propuestas propuestas, EdicionDelDirectorio directorio, Historial historial,
            Transaccion transaccion, Clock reloj) {
        this.propuestas = propuestas;
        this.directorio = directorio;
        this.historial = historial;
        this.transaccion = transaccion;
        this.reloj = reloj;
    }

    /**
     * Lo que decide quien aprueba.
     *
     * @param vigencia              vacía en un aviso o al retirar una función: lo que había queda descartado
     * @param contactoInstitucional si comprobó que el contacto no es de una persona (ADR 14)
     */
    public record Decision(Optional<Vigencia.Estado> vigencia, boolean contactoInstitucional) {
    }

    /** @param version la que vio quien revisa */
    public Propuesta aprobar(UUID id, long version, Usuario revisor, Decision decision) {
        return resolver(id, version, propuesta -> {
            Propuesta aprobada = propuesta.aprobar(revisor.id(), ahora());
            if (!propuesta.laPuedeAprobar(revisor)) {
                throw new PropuestaRechazada(Motivo.PROPIA, propuesta.institucion().isEmpty()
                        ? "Un alta propia la tiene que aprobar otra persona."
                        : "Es tu propuesta: la tiene que aprobar otra persona, porque no representás a esa institución.");
            }
            historial.registrar(publicar(aprobada, revisor, decision));
            return aprobada;
        });
    }

    public Propuesta rechazar(UUID id, long version, Usuario revisor, MotivoDeRechazo motivo) {
        return resolver(id, version, propuesta -> propuesta.rechazar(revisor.id(), motivo, ahora()));
    }

    public Propuesta pedirDatos(UUID id, long version, String pedido) {
        return resolver(id, version, propuesta -> propuesta.pedirDatos(pedido));
    }

    private Propuesta resolver(UUID id, long version, UnaryOperator<Propuesta> paso) {
        return transaccion.ejecutar(() -> {
            Propuesta propuesta = propuestas.paraResolver(id).orElseThrow(EnvioDePropuestas::inexistente);
            if (propuesta.version() != version) {
                throw new PropuestaRechazada(Motivo.MODIFICADA, "Otra persona ya cambió esta propuesta. Volvé a cargar la lista.");
            }
            Propuesta resuelta = paso.apply(propuesta);
            propuestas.actualizar(resuelta);
            return resuelta;
        });
    }

    private Cambio publicar(Propuesta p, Usuario revisor, Decision decision) {
        Fuente fuente = p.fuente().orElseThrow();
        return switch (p.contenido()) {
            case Alta alta -> {
                Vigencia vigencia = vigencia(decision);
                if (alta.datos().keySet().stream().anyMatch(Campo::esDeContacto)) {
                    exigirInstitucional(decision);
                }
                Ficha nueva = ficha(alta, fuente, vigencia);
                directorio.agregarInstitucion(nueva);
                yield cambio(p, revisor, UUID.fromString(nueva.institucion().id()), Cambio.ALTA, Optional.empty(),
                        Optional.of(alta.nombre()), vigencia.estado());
            }
            case CorreccionDeDato c -> {
                Vigencia vigencia = vigencia(decision);
                if (c.campo().esDeContacto()) {
                    exigirInstitucional(decision);
                }
                Ficha ficha = paraEditar(p);
                Optional<Dato> anterior = c.reemplazaA().map(id -> vigente(id, ficha));
                if (ficha.datos().stream().anyMatch(d -> d.campo() == c.campo() && d.valor().equals(c.valor()) && estaVigente(d))) {
                    throw modificado("La ficha ya tiene ese valor.");
                }
                UUID institucion = p.institucion().orElseThrow();
                anterior.ifPresent(d -> directorio.descartarDato(d.id(), hoy()));
                directorio.agregarDato(institucion, dato(c.campo(), c.valor(), fuente, vigencia));
                yield cambio(p, revisor, institucion, c.campo().name(), anterior.map(Dato::valor), Optional.of(c.valor()),
                        vigencia.estado());
            }
            case CorreccionDeAtributo c -> {
                Vigencia vigencia = vigencia(decision);
                Optional<String> actual = c.atributo().de(paraEditar(p));
                if (!actual.equals(p.valorVisto())) {
                    throw modificado("La ficha cambió después de que se envió la propuesta.");
                }
                UUID institucion = p.institucion().orElseThrow();
                directorio.cambiarAtributo(institucion, c.atributo(), c.valor());
                yield cambio(p, revisor, institucion, c.atributo().name(), actual, Optional.of(c.valor()), vigencia.estado());
            }
            case AvisoDeDato aviso -> {
                Dato dato = vigente(aviso.dato(), paraEditar(p));
                directorio.descartarDato(dato.id(), hoy());
                yield cambio(p, revisor, p.institucion().orElseThrow(), dato.campo().name(), Optional.of(dato.valor()),
                        Optional.empty(), Vigencia.Estado.DESCARTADO);
            }
            case CambioDeCobertura c -> {
                Ficha ficha = paraEditar(p);
                Optional<Cobertura> actual = c.actual(ficha);
                Optional<String> descripcion = actual.map(Cobertura::descripcion);
                if (!descripcion.equals(p.valorVisto())) {
                    throw modificado("La ficha cambió después de que se envió la propuesta.");
                }
                UUID institucion = p.institucion().orElseThrow();
                if (c.retira()) {
                    directorio.descartarCobertura(actual.orElseThrow().id(), hoy());
                    yield cambio(p, revisor, institucion, Cambio.COBERTURA, descripcion, Optional.empty(),
                            Vigencia.Estado.DESCARTADO);
                }
                // Si la había cumplido antes, es la misma cobertura que vuelve a valer.
                UUID id = ficha.cobertura(c.funcion()).map(Cobertura::id).orElseGet(UUID::randomUUID);
                Cobertura nueva = cobertura(id, ficha.atencionPrincipal(), c, fuente, vigencia(decision));
                directorio.guardarCobertura(nueva);
                yield cambio(p, revisor, institucion, Cambio.COBERTURA, descripcion, Optional.of(nueva.descripcion()),
                        nueva.vigencia().estado());
            }
            case Borrado borrado -> throw new IllegalStateException("una propuesta borrada ya está rechazada");
        };
    }

    private Ficha paraEditar(Propuesta p) {
        return p.institucion().flatMap(directorio::paraEditar).orElseThrow();
    }

    /** Lo que no se informó queda vacío: coordenadas, gestión y necesidades. */
    private Ficha ficha(Alta alta, Fuente fuente, Vigencia vigencia) {
        Sede sede = new Sede(UUID.randomUUID(), alta.localidad(), alta.direccion(), Optional.empty(), Optional.empty());
        Atencion principal = new Atencion(UUID.randomUUID(), sede, true);
        List<Cobertura> coberturas = alta.cobertura().stream()
                .map(c -> cobertura(UUID.randomUUID(), principal, c, fuente, vigencia)).toList();
        Institucion institucion = new Institucion(UUID.randomUUID().toString(), alta.nombre(), alta.localidad(), alta.tipo(),
                Optional.empty(), Cobertura.funciones(coberturas), Set.of(), Map.of());
        List<Dato> datos = alta.datos().entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(d -> dato(d.getKey(), d.getValue(), fuente, vigencia)).toList();
        return new Ficha(institucion, List.of(principal), List.of(), Optional.empty(), List.of(fuente), Optional.empty(), datos,
                coberturas);
    }

    private Cobertura cobertura(UUID id, Atencion atencion, CambioDeCobertura c, Fuente fuente, Vigencia vigencia) {
        return new Cobertura(id, atencion, directorio.funcion(c.funcion()).orElseThrow(), c.localidades(), Optional.of(fuente),
                vigencia);
    }

    private static Dato dato(Campo campo, String valor, Fuente fuente, Vigencia vigencia) {
        return new Dato(UUID.randomUUID(), campo, valor, Optional.of(fuente), vigencia, Optional.empty());
    }

    private Cambio cambio(Propuesta p, Usuario revisor, UUID institucion, String que, Optional<String> anterior,
            Optional<String> nuevo, Vigencia.Estado vigencia) {
        return new Cambio(UUID.randomUUID(), institucion, p.id(), que, anterior, nuevo, vigencia, p.fuente().orElseThrow(),
                p.autor(), revisor.id(), revisor.rol(), p.resolucion().orElseThrow().cuando());
    }

    /** Confirmado vale desde hoy, que es cuando alguien lo comprobó. */
    private Vigencia vigencia(Decision decision) {
        Vigencia.Estado estado = decision.vigencia().filter(v -> v != Vigencia.Estado.DESCARTADO)
                .orElseThrow(() -> PropuestaRechazada.invalida("Falta elegir la vigencia."));
        return new Vigencia(estado, estado == Vigencia.Estado.CONFIRMADO ? Optional.of(hoy()) : Optional.empty());
    }

    private static void exigirInstitucional(Decision decision) {
        if (!decision.contactoInstitucional()) {
            throw PropuestaRechazada.invalida("Falta confirmar que el contacto es de la institución y no de una persona.");
        }
    }

    private static Dato vigente(UUID id, Ficha ficha) {
        return ficha.datos().stream().filter(d -> d.id().equals(id) && estaVigente(d)).findFirst()
                .orElseThrow(() -> modificado("El dato cambió después de que se envió la propuesta."));
    }

    private static boolean estaVigente(Dato dato) {
        return dato.vigencia().estado() != Vigencia.Estado.DESCARTADO;
    }

    private static PropuestaRechazada modificado(String mensaje) {
        return new PropuestaRechazada(Motivo.DATO_MODIFICADO, mensaje);
    }

    private Fecha hoy() {
        return new Fecha(LocalDate.now(reloj).toString());
    }

    /** PostgreSQL guarda microsegundos. */
    private Instant ahora() {
        return reloj.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
