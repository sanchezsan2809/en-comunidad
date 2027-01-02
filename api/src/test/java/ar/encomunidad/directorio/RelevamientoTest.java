package ar.encomunidad.directorio;

import static org.junit.jupiter.api.Assertions.assertEquals;

import ar.encomunidad.directorio.Relevamiento.Estado;
import ar.encomunidad.directorio.Relevamiento.EstadoEnLocalidad;
import ar.encomunidad.directorio.Relevamiento.FuncionRelevada;
import ar.encomunidad.red.Coordenada;
import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.Necesidad;
import ar.encomunidad.red.TipoInstitucion;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RelevamientoTest {

    private static final Localidad NORTE = new Localidad("Norte");
    private static final Localidad SUR = new Localidad("Sur");
    private static final Funcion LOCAL = new Funcion("servicio-local", "Servicio Local", false);
    private static final Funcion ZONAL = new Funcion("servicio-zonal", "Servicio Zonal", false);
    private static final Funcion JEFATURA = new Funcion("jefatura", "Jefatura", false, true);

    private final List<Ficha> fichas = new ArrayList<>();

    @Test
    @DisplayName("RF-37: cubierta si alguien atiende la localidad, aunque otra no informe su territorio")
    void cubierta() {
        fichas.addAll(List.of(ficha("Local", LOCAL, Vigencia.Estado.POR_CONFIRMAR, NORTE),
                ficha("Sin territorio", LOCAL, Vigencia.Estado.CONFIRMADO)));
        assertEquals(List.of(Estado.CUBIERTA, Estado.SIN_TERRITORIO), estados(LOCAL));
        assertEquals(List.of("Local", "Sin territorio"), quienes(LOCAL, Optional.of(NORTE)));
        assertEquals(List.of("Sin territorio"), quienes(LOCAL, Optional.of(SUR)));
    }

    @Test
    @DisplayName("Falta cargar si quienes la cumplen atienden otras localidades o están descartados")
    void sinCargar() {
        fichas.addAll(List.of(ficha("Del sur", LOCAL, Vigencia.Estado.CONFIRMADO, SUR),
                ficha("Descartada", LOCAL, Vigencia.Estado.DESCARTADO, NORTE),
                ficha("Descartada sin territorio", LOCAL, Vigencia.Estado.DESCARTADO)));
        assertEquals(List.of(Estado.SIN_CARGAR, Estado.CUBIERTA), estados(LOCAL));
        assertEquals(List.of(), quienes(LOCAL, Optional.of(NORTE)));
        assertEquals(List.of("Del sur"), quienes(LOCAL, Optional.empty()));
    }

    @Test
    @DisplayName("RN-01: mientras falte, dice a quién se recurre, solo si alguien cumple el respaldo para esa localidad")
    void respaldo() {
        assertEquals(List.of(Optional.empty(), Optional.empty()), respaldos());
        fichas.add(ficha("Zonal", ZONAL, Vigencia.Estado.CONFIRMADO, NORTE));
        assertEquals(List.of(Optional.of(ZONAL), Optional.empty()), respaldos());
        // Falta igual: el respaldo no cubre la función.
        assertEquals(List.of(Estado.SIN_CARGAR, Estado.SIN_CARGAR), estados(LOCAL));
        fichas.add(ficha("Zonal sin territorio", ZONAL, Vigencia.Estado.CONFIRMADO));
        assertEquals(List.of(Optional.of(ZONAL), Optional.of(ZONAL)), respaldos());
        fichas.add(ficha("Sin territorio", LOCAL, Vigencia.Estado.CONFIRMADO));
        assertEquals(List.of(Optional.empty(), Optional.empty()), respaldos());
    }

    @Test
    @DisplayName("Una función distrital tiene un solo estado, y se ve qué territorio informó cada institución")
    void distrital() {
        assertEquals(List.of(new EstadoEnLocalidad(Optional.empty(), Estado.SIN_CARGAR, Optional.empty())),
                relevada(JEFATURA, Optional.of(NORTE)).estados());
        fichas.add(ficha("Descartada", JEFATURA, Vigencia.Estado.DESCARTADO));
        assertEquals(List.of(Estado.SIN_CARGAR), estados(JEFATURA));
        fichas.add(ficha("Del sur", JEFATURA, Vigencia.Estado.POR_CONFIRMAR, SUR));
        FuncionRelevada enElNorte = relevada(JEFATURA, Optional.of(NORTE));
        assertEquals(List.of(new EstadoEnLocalidad(Optional.empty(), Estado.CUBIERTA, Optional.empty())), enElNorte.estados());
        assertEquals(Set.of(SUR), enElNorte.quienes().getFirst().cobertura().localidades());
    }

    @Test
    @DisplayName("RF-19: cuenta las fichas por la localidad de su sede, con los ceros")
    void conteos() {
        fichas.addAll(List.of(ficha("Salita", NORTE, true, Set.of(Necesidad.SALUD)),
                ficha("Club", NORTE, false, Set.of(Necesidad.SALUD, Necesidad.DEPORTE_Y_RECREACION)),
                ficha("Otra salita", SUR, false, Set.of(Necesidad.SALUD))));
        Relevamiento norte = relevar(Optional.of(NORTE));
        assertEquals(List.of(2, 1), List.of(norte.fichas(), norte.sinCoordenadas()));
        assertEquals(2, norte.porNecesidad().get(Necesidad.SALUD));
        assertEquals(1, norte.porNecesidad().get(Necesidad.DEPORTE_Y_RECREACION));
        assertEquals(0, norte.porNecesidad().get(Necesidad.CULTURA_Y_LECTURA));
        assertEquals(Necesidad.values().length, norte.porNecesidad().size());
        Relevamiento todo = relevar(Optional.empty());
        assertEquals(List.of(3, 2), List.of(todo.fichas(), todo.sinCoordenadas()));
        assertEquals(3, todo.porNecesidad().get(Necesidad.SALUD));
    }

    private List<Estado> estados(Funcion funcion) {
        return relevada(funcion, Optional.empty()).estados().stream().map(EstadoEnLocalidad::estado).toList();
    }

    private List<Optional<Funcion>> respaldos() {
        return relevada(LOCAL, Optional.empty()).estados().stream().map(EstadoEnLocalidad::respaldo).toList();
    }

    private List<String> quienes(Funcion funcion, Optional<Localidad> localidad) {
        return relevada(funcion, localidad).quienes().stream().map(o -> o.ficha().institucion().nombre()).toList();
    }

    private FuncionRelevada relevada(Funcion funcion, Optional<Localidad> localidad) {
        return relevar(localidad).funciones().stream().filter(f -> f.funcion().equals(funcion)).findFirst().orElseThrow();
    }

    private Relevamiento relevar(Optional<Localidad> localidad) {
        return Relevamiento.de(new DirectorioFijo(fichas), localidad);
    }

    private static Ficha ficha(String nombre, Funcion funcion, Vigencia.Estado estado, Localidad... territorio) {
        Atencion atencion = atencion(NORTE, true);
        List<Cobertura> coberturas = List.of(new Cobertura(UUID.randomUUID(), atencion, funcion, Set.of(territorio),
                Optional.empty(), new Vigencia(estado, Optional.empty())));
        return ficha(nombre, NORTE, atencion, coberturas, Set.of());
    }

    private static Ficha ficha(String nombre, Localidad localidad, boolean conPunto, Set<Necesidad> necesidades) {
        return ficha(nombre, localidad, atencion(localidad, conPunto), List.of(), necesidades);
    }

    private static Atencion atencion(Localidad localidad, boolean conPunto) {
        return new Atencion(UUID.randomUUID(), new Sede(UUID.randomUUID(), localidad, Optional.empty(),
                Optional.of(new Coordenada(-34.4, -58.8)).filter(p -> conPunto), Optional.empty()), true);
    }

    private static Ficha ficha(String nombre, Localidad localidad, Atencion atencion, List<Cobertura> coberturas,
            Set<Necesidad> necesidades) {
        Institucion institucion = new Institucion(nombre, nombre, localidad, new TipoInstitucion("Ficticia"),
                atencion.sede().punto(), Cobertura.funciones(coberturas), necesidades, Map.of());
        return new Ficha(institucion, List.of(atencion), List.of(), Optional.empty(), List.of(), Optional.empty(), List.of(),
                coberturas);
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
            return List.of(LOCAL, ZONAL, JEFATURA);
        }
    }
}
