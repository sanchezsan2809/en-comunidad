package ar.encomunidad.propuestas;

import ar.encomunidad.directorio.Atributo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Fuente;
import ar.encomunidad.propuestas.Contenido.Alta;
import ar.encomunidad.propuestas.Contenido.AvisoDeDato;
import ar.encomunidad.propuestas.Contenido.CambioDeCobertura;
import ar.encomunidad.propuestas.Contenido.CorreccionDeAtributo;
import ar.encomunidad.propuestas.Contenido.CorreccionDeDato;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.TipoInstitucion;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class ContenidoTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 30);

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "TELEFONO  | 0230-400-0009",
            "TELEFONO  | (0230) 400-0009 int. 12",
            "TELEFONO  | 107",
            "CORREO    | salud@example.com",
            "INSTAGRAM | @salud.acacias",
            "INSTAGRAM | https://www.instagram.com/salud.acacias/",
            "CONTACTO  | Secretaría: 0230-400-0006",
            "HORARIO   | Lunes a viernes de 8 a 16"})
    @DisplayName("Acepta los valores con la forma de su campo")
    void valido(Campo campo, String valor) {
        assertEquals(valor, dato(campo, valor).valor());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "TELEFONO  | 12",
            "TELEFONO  | 0230-400-0009 preguntar en mesa de entradas",
            "TELEFONO  | sin teléfono",
            "CORREO    | salud@",
            "INSTAGRAM | salud acacias",
            "INSTAGRAM | https://example.com/salud",
            "HORARIO   | ''"})
    @DisplayName("Rechaza lo que no tiene la forma de su campo, sin citarlo")
    void invalido(Campo campo, String valor) {
        String mensaje = invalida(() -> dato(campo, valor));
        assertTrue(valor.isEmpty() || !mensaje.contains(valor));
    }

    @Test
    @DisplayName("Une los espacios y rechaza signos de control, vacíos y textos demasiado largos")
    void textos() {
        assertEquals("Martes de 9 a 12", dato(Campo.HORARIO, "  Martes\n de 9\t a 12 ").valor());
        assertEquals(600, dato(Campo.HORARIO, "a".repeat(600)).valor().length());
        invalida(() -> dato(Campo.HORARIO, "a".repeat(601)));
        invalida(() -> dato(Campo.HORARIO, "a\0b"));
        invalida(() -> dato(Campo.HORARIO, null));
        invalida(() -> new CorreccionDeAtributo(Atributo.NOMBRE, "a".repeat(201)));
    }

    @ParameterizedTest
    @EnumSource(names = {"FUNCION", "DIRECCION_ANTERIOR", "OBSERVACIONES", "REVISION"})
    @DisplayName("Las funciones, los antecedentes y las notas no se proponen")
    void camposReservados(Campo campo) {
        invalida(() -> dato(campo, "algo"));
        invalida(() -> alta(Map.of(campo, "algo")));
    }

    @Test
    @DisplayName("Falta lo que identifica a cada contenido")
    void incompletos() {
        invalida(() -> dato(null, "algo"));
        invalida(() -> new CorreccionDeAtributo(null, "algo"));
        invalida(() -> new AvisoDeDato(null));
        invalida(() -> new Alta(" ", new Localidad("Norte"), new TipoInstitucion("Salud"), Optional.empty(), Map.of(), Optional.empty()));
    }

    @Test
    @DisplayName("Un alta revisa cada dato, y su dirección va aparte")
    void altas() {
        assertEquals(Optional.empty(), alta(Map.of()).direccion());
        invalida(() -> alta(Map.of(Campo.CORREO, "no es un correo")));
        invalida(() -> alta(Map.of(Campo.DIRECCION, "Calle Ficticia 1")));
    }

    @Test
    @DisplayName("Un cambio de función puede no saber el territorio. Al retirarla no lo lleva, y un alta no retira")
    void coberturas() {
        Set<Localidad> norte = Set.of(new Localidad("Norte"));
        CambioDeCobertura sinTerritorio = new CambioDeCobertura("ninez", Set.of(), false);
        CambioDeCobertura retiro = new CambioDeCobertura("ninez", Set.of(), true);
        assertTrue(sinTerritorio.mismoTema(new CambioDeCobertura("ninez", norte, false)));
        assertFalse(sinTerritorio.mismoTema(retiro));
        assertFalse(sinTerritorio.mismoTema(new CambioDeCobertura("cultura", Set.of(), false)));
        invalida(() -> new CambioDeCobertura(null, norte, false));
        invalida(() -> new CambioDeCobertura("ninez", norte, true));
        invalida(() -> new Alta("Nueva (ficticia)", new Localidad("Norte"), new TipoInstitucion("Salud"), Optional.empty(),
                Map.of(), Optional.of(retiro)));
    }

    @Test
    @DisplayName("Al responder se corrige lo mismo, no otra cosa")
    void mismoTema() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        Contenido telefono = new CorreccionDeDato(Campo.TELEFONO, "107", Optional.of(a));
        assertTrue(telefono.mismoTema(new CorreccionDeDato(Campo.TELEFONO, "911", Optional.of(a))));
        assertFalse(telefono.mismoTema(new CorreccionDeDato(Campo.TELEFONO, "107", Optional.of(b))));
        assertFalse(telefono.mismoTema(new CorreccionDeDato(Campo.CONTACTO, "107", Optional.of(a))));
        assertFalse(telefono.mismoTema(new AvisoDeDato(a)));
        assertTrue(new AvisoDeDato(a).mismoTema(new AvisoDeDato(a)));
        assertFalse(new AvisoDeDato(a).mismoTema(new AvisoDeDato(b)));
        assertTrue(alta(Map.of()).mismoTema(alta(Map.of(Campo.TELEFONO, "107"))));
        assertFalse(new CorreccionDeAtributo(Atributo.NOMBRE, "a").mismoTema(new CorreccionDeAtributo(Atributo.TIPO, "a")));
    }

    @Test
    @DisplayName("Un documento lleva nombre. El enlace y la fecha pueden faltar, y no se inventan")
    void documento() {
        Fuente sola = documento("Guía ficticia", null, null);
        assertEquals(Optional.empty(), sola.enlace());
        assertEquals(Optional.empty(), sola.fecha());
        assertEquals("2026", documento("Guía", "https://example.com/guia", "2026").fecha().orElseThrow().iso());
        String largo = "https://example.com/" + "a".repeat(300);
        assertEquals(largo, documento("Guía", largo, null).enlace().orElseThrow().toString());
        invalida(() -> documento("Guía", largo + "a".repeat(300), null));
        invalida(() -> documento("", null, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "example.com", "https://", "ftp://example.com", "https://a b"})
    @DisplayName("Un enlace que no es web se rechaza")
    void enlaces(String enlace) {
        invalida(() -> documento("Guía", enlace, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027", "2026-12-31", "2026-02-30", "30/12/2026", "ayer"})
    @DisplayName("Una fecha futura o que no existe se rechaza")
    void fechas(String fecha) {
        invalida(() -> documento("Guía", null, fecha));
        invalida(() -> Respaldo.confirmacion(Optional.of(fecha), HOY));
    }

    @Test
    @DisplayName("La confirmación de la institución exige el día")
    void confirmacion() {
        assertEquals("2026-12-30", Respaldo.confirmacion(Optional.of("2026-12-30"), HOY).fecha().orElseThrow().iso());
        invalida(() -> Respaldo.confirmacion(Optional.of("2026"), HOY));
        invalida(() -> Respaldo.confirmacion(Optional.empty(), HOY));
    }

    private static CorreccionDeDato dato(Campo campo, String valor) {
        return new CorreccionDeDato(campo, valor, Optional.empty());
    }

    private static Alta alta(Map<Campo, String> datos) {
        return new Alta("Institución (ficticia)", new Localidad("Norte"), new TipoInstitucion("Salud"), Optional.of(" "), datos,
                Optional.empty());
    }

    private static Fuente documento(String nombre, String enlace, String fecha) {
        return Respaldo.documento(nombre, Optional.ofNullable(enlace), Optional.ofNullable(fecha), HOY);
    }

    private static String invalida(Executable caso) {
        PropuestaRechazada e = assertThrows(PropuestaRechazada.class, caso);
        assertEquals(PropuestaRechazada.Motivo.INVALIDA, e.motivo());
        return e.getMessage();
    }
}
