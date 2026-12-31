package ar.encomunidad.recorridos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.directorio.Atencion;
import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Directorio;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.directorio.Perimetro;
import ar.encomunidad.directorio.Recursero;
import ar.encomunidad.directorio.Sede;
import ar.encomunidad.directorio.Vigencia;
import ar.encomunidad.directorio.Vigencia.Estado;
import ar.encomunidad.recorridos.RecorridoLocal.PasoLocal;
import ar.encomunidad.recorridos.Resolucion.Resultado;
import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.TipoInstitucion;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConsultaDeRecorridoTest {

    private static final Localidad NORTE = new Localidad("Norte");
    private static final Localidad SUR = new Localidad("Sur");
    private static final Funcion LOCAL = new Funcion("servicio-local", "Servicio Local", false);
    private static final Funcion ZONAL = new Funcion("servicio-zonal", "Servicio Zonal", false);
    private static final Fuente GUIA = new Fuente("Guía ficticia", Optional.empty(), Optional.empty());
    private static final Institucion ESCUELA = ficha("Escuela", LOCAL, Estado.DESCARTADO, NORTE).institucion();

    private final List<Ficha> fichas = new ArrayList<>();
    private final List<Recorrido> recorridos = new ArrayList<>(List.of(recorrido("consumo", 1)));

    @Test
    @DisplayName("Quien atiende la localidad de la escuela va antes que todos los demás")
    void enLaLocalidad() {
        fichas.addAll(List.of(ficha("Local", LOCAL, Estado.POR_CONFIRMAR, NORTE, SUR), ficha("Sin territorio", LOCAL, Estado.CONFIRMADO),
                ficha("Zonal", ZONAL, Estado.CONFIRMADO, NORTE)));
        comprobar(Resultado.EN_LA_LOCALIDAD, "Local");
    }

    @Test
    @DisplayName("Un territorio sin informar va antes que el respaldo: no prueba que no haya Servicio Local")
    void sinTerritorio() {
        fichas.addAll(List.of(ficha("Otra zona", LOCAL, Estado.CONFIRMADO, SUR), ficha("Sin territorio", LOCAL, Estado.CONFIRMADO),
                ficha("Zonal", ZONAL, Estado.CONFIRMADO, NORTE)));
        comprobar(Resultado.SIN_TERRITORIO, "Sin territorio");
    }

    @Test
    @DisplayName("RN-01: el respaldo corresponde solo si nadie cumple la función para esa localidad")
    void porRespaldo() {
        fichas.addAll(List.of(ficha("Otra zona", LOCAL, Estado.CONFIRMADO, SUR), ficha("Zonal", ZONAL, Estado.CONFIRMADO, NORTE),
                ficha("Zonal sin territorio", ZONAL, Estado.CONFIRMADO)));
        assertEquals(LOCAL, comprobar(Resultado.POR_RESPALDO, "Zonal").funcion());
        fichas.remove(1);
        assertEquals(Set.of(), comprobar(Resultado.POR_RESPALDO, "Zonal sin territorio").organismos().getFirst().cobertura().localidades());
    }

    @Test
    @DisplayName("Una cobertura descartada no cuenta, ni para la función ni para su respaldo")
    void faltaCargar() {
        comprobar(Resultado.FALTA_CARGAR);
        fichas.addAll(List.of(ficha("Local", LOCAL, Estado.DESCARTADO, NORTE), ficha("Sin territorio", LOCAL, Estado.DESCARTADO),
                ficha("Zonal", ZONAL, Estado.DESCARTADO, NORTE), ficha("Zonal lejano", ZONAL, Estado.CONFIRMADO, SUR)));
        comprobar(Resultado.FALTA_CARGAR);
    }

    @Test
    @DisplayName("Deja solo los pasos que corresponden, con su orden original")
    void pasos() {
        Contexto adulta = new Contexto(Optional.of(Edad.ADULTA), Optional.empty(), Optional.empty());
        assertEquals(List.of(1, 3), consultar(OptionalInt.empty(), adulta, true).orElseThrow().pasos().stream()
                .map(p -> p.paso().orden()).toList());
        List<PasoLocal> todos = consultar(OptionalInt.empty(), Contexto.SIN_RESPUESTAS, true).orElseThrow().pasos();
        assertEquals(List.of(Set.of(), Set.of(Pregunta.EDAD), Set.of()), todos.stream().map(PasoLocal::dependeDe).toList());
        assertTrue(todos.getFirst().resolucion().isEmpty());
    }

    @Test
    @DisplayName("Un borrador se ve solo si se piden borradores, y uno retirado nunca")
    void visibilidad() {
        assertEquals(Optional.empty(), version(OptionalInt.empty(), false));
        assertEquals(Optional.empty(), version(OptionalInt.of(1), false));
        assertEquals(List.of(), consulta().disponibles(false));
        assertEquals(Optional.of(1), version(OptionalInt.empty(), true));

        Validacion validacion = new Validacion("Coordinación (ficticia)", LocalDate.EPOCH);
        recorridos.clear();
        recorridos.addAll(List.of(recorrido("consumo", 1).publicar(validacion).retirar(), recorrido("consumo", 2),
                recorrido("consumo", 3).publicar(validacion), recorrido("consumo", 4), recorrido("consumo", 5), recorrido("otra", 1)));
        assertEquals(Optional.of(3), version(OptionalInt.empty(), false));
        assertEquals(Optional.of(3), version(OptionalInt.empty(), true));
        assertEquals(Optional.of(4), version(OptionalInt.of(4), true));
        assertEquals(Optional.empty(), version(OptionalInt.of(4), false));
        assertEquals(Optional.empty(), version(OptionalInt.of(1), true));
        assertEquals(List.of("consumo 3"), disponibles(false));
        assertEquals(List.of("consumo 3", "consumo 5", "otra 1"), disponibles(true));
    }

    private Resolucion comprobar(Resultado resultado, String... organismos) {
        Resolucion r = consultar(OptionalInt.empty(), Contexto.SIN_RESPUESTAS, true).orElseThrow().pasos().getLast()
                .resolucion().orElseThrow();
        assertEquals(resultado, r.resultado());
        assertEquals(List.of(organismos), r.organismos().stream().map(o -> o.ficha().institucion().nombre()).toList());
        return r;
    }

    private Optional<Integer> version(OptionalInt pedida, boolean conBorradores) {
        return consultar(pedida, Contexto.SIN_RESPUESTAS, conBorradores).map(r -> r.recorrido().version());
    }

    private List<String> disponibles(boolean conBorradores) {
        return consulta().disponibles(conBorradores).stream().map(r -> r.situacion().codigo() + " " + r.version()).toList();
    }

    private Optional<RecorridoLocal> consultar(OptionalInt version, Contexto contexto, boolean conBorradores) {
        return consulta().para("consumo", version, ESCUELA, contexto, conBorradores);
    }

    private ConsultaDeRecorrido consulta() {
        return new ConsultaDeRecorrido(() -> recorridos, new DirectorioFijo(fichas));
    }

    private static Recorrido recorrido(String situacion, int version) {
        Condicion menor = new Condicion(Optional.of(Edad.MENOR_DE_18), Optional.empty(), Optional.empty());
        return new Recorrido(new Situacion(situacion, "Situación ficticia", Optional.empty()), version, EstadoDeRecorrido.BORRADOR,
                GUIA, Optional.empty(), List.of(
                        new Paso(1, "Escuchar", 1, Condicion.SIEMPRE, Optional.empty(), List.of()),
                        new Paso(2, "Avisar", 2, menor, Optional.empty(), List.of()),
                        new Paso(3, "Coordinar", 3, Condicion.SIEMPRE, Optional.of(LOCAL), List.of())), List.of());
    }

    private static Ficha ficha(String nombre, Funcion funcion, Estado estado, Localidad... territorio) {
        Atencion atencion = new Atencion(UUID.randomUUID(),
                new Sede(UUID.randomUUID(), NORTE, Optional.empty(), Optional.empty(), Optional.empty()), true);
        List<Cobertura> coberturas = List.of(new Cobertura(UUID.randomUUID(), atencion, funcion, Set.of(territorio),
                Optional.empty(), new Vigencia(estado, Optional.empty())));
        Institucion institucion = new Institucion(nombre, nombre, NORTE, new TipoInstitucion("Ficticia"), Optional.empty(),
                Cobertura.funciones(coberturas), Set.of(), Map.of());
        return new Ficha(institucion, List.of(atencion), List.of(), Optional.empty(), List.of(), Optional.empty(), List.of(), coberturas);
    }

    private record DirectorioFijo(List<Ficha> fichas) implements Directorio {

        @Override
        public Optional<Funcion> respaldo(Funcion funcion) {
            return Optional.of(ZONAL).filter(z -> funcion.equals(LOCAL));
        }

        @Override
        public Optional<Ficha> porId(String id) {
            return Optional.empty();
        }

        @Override
        public List<Localidad> localidades() {
            return List.of(NORTE, SUR);
        }

        @Override
        public Optional<Perimetro> perimetro(Localidad localidad) {
            return Optional.empty();
        }

        @Override
        public List<Recursero> recurseros() {
            return List.of();
        }

        @Override
        public List<Funcion> funciones() {
            return List.of(LOCAL, ZONAL);
        }
    }
}
