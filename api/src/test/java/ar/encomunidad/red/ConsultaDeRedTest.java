package ar.encomunidad.red;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConsultaDeRedTest {

    private static final Localidad NORTE = new Localidad("Norte");
    private static final Localidad SUR = new Localidad("Sur");

    // 0,01 grados de latitud son unos 1,11 km.
    private final Institucion escuela = institucion("escuela", NORTE, -34.40, null);
    private final Institucion club = institucion("club", NORTE, -34.41, null);
    private final Institucion salita = institucion("salita", SUR, -34.42, null);
    private final Institucion museo = institucion("museo", NORTE, -34.50, null);
    private final Institucion comedor = institucion("comedor", NORTE, null, null);
    private final Institucion ninezLejos = institucion("ninez-lejos", SUR, -34.60, "Niñez");
    private final Institucion ninezCerca = institucion("ninez-cerca", SUR, -34.55, "Niñez");

    private final ConsultaDeRed consulta = new ConsultaDeRed(
            List.of(escuela, club, salita, museo, comedor, ninezLejos, ninezCerca));

    @Test
    @DisplayName("RF-03: la localidad entra completa, sin imponer un radio")
    void localidadCompleta() {
        RedCercana red = consulta.desde(escuela, new MismaLocalidad(NORTE), Filtros.ninguno());
        assertEquals(List.of("club", "museo", "comedor"), ids(red.efectores()));
    }

    @Test
    @DisplayName("RF-04: a 5 km entran localidades vecinas y quedan afuera las sedes sin punto")
    void radio() {
        RedCercana red = consulta.desde(escuela, RadioEnKm.alrededorDe(escuela, 5), Filtros.ninguno());
        assertEquals(List.of("club", "salita"), ids(red.efectores()));
    }

    @Test
    @DisplayName("RF-04: no se inventa la distancia de una sede pendiente")
    void sinDistanciaInventada() {
        RedCercana red = consulta.desde(escuela, new MismaLocalidad(NORTE), Filtros.ninguno());
        assertTrue(red.efectores().getLast().distanciaKm().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> RadioEnKm.alrededorDe(comedor, 5));
    }

    @Test
    @DisplayName("RF-07: la red esencial se ve aunque exceda alcance y filtros, con la más cercana primero")
    void redEsencial() {
        RedCercana red = consulta.desde(escuela, RadioEnKm.alrededorDe(escuela, 1), Filtros.porTipo(new TipoInstitucion("inexistente")));
        assertEquals(List.of("ninez-cerca"), ids(red.principales()));
        assertEquals(List.of("ninez-lejos"), ids(red.otrasSedes()));
        assertTrue(red.efectores().isEmpty());
    }

    @Test
    @DisplayName("RF-07: también con solo el filtro de recursero, caso que el MVP no cumple")
    void redEsencialSoloConRecursero() {
        RedCercana red = consulta.explorar(new TodoElPartido(), Filtros.porRecursero("zona-a"));
        assertEquals(1, red.principales().size());
    }

    @Test
    @DisplayName("RF-12: un recursero suma sedes externas sin cambiar su localidad")
    void sedeExterna() {
        Institucion externa = new Institucion("externa", "externa", SUR, new TipoInstitucion("Salud"),
                Optional.empty(), Optional.empty(), Set.of(Necesidad.SALUD), Map.of("zona-a", Set.of(NORTE)));
        ConsultaDeRed conExterna = new ConsultaDeRed(List.of(externa));
        assertEquals(0, conExterna.explorar(new MismaLocalidad(NORTE), Filtros.ninguno()).efectores().size());
        RedCercana red = conExterna.explorar(new MismaLocalidad(NORTE, Optional.of("zona-a")),
                Filtros.porRecursero("zona-a").and(Filtros.porNecesidad(Necesidad.SALUD)));
        assertEquals(SUR, red.efectores().getFirst().institucion().localidad());
    }

    @Test
    @DisplayName("Una coordenada fuera de rango se rechaza")
    void coordenadaInvalida() {
        assertThrows(IllegalArgumentException.class, () -> new Coordenada(-134, 0));
        assertThrows(IllegalArgumentException.class, () -> new Coordenada(Double.NaN, 0));
    }

    private static List<String> ids(List<Efector> efectores) {
        return efectores.stream().map(e -> e.institucion().id()).toList();
    }

    private static Institucion institucion(String id, Localidad localidad, Double latitud, String familia) {
        return new Institucion(id, id, localidad, new TipoInstitucion("General"),
                Optional.ofNullable(latitud).map(l -> new Coordenada(l, -58.9)),
                Optional.ofNullable(familia).map(ServicioEsencial::new), Set.of(), Map.of());
    }
}
