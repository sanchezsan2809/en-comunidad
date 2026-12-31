package ar.encomunidad.directorio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.directorio.Vigencia.Estado;
import ar.encomunidad.red.Coordenada;
import ar.encomunidad.red.Funcion;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.TipoInstitucion;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FichaTest {

    private static final Optional<Fuente> GUIA = fuente("Guía ficticia");
    private static final Optional<Fuente> OTRA_GUIA = fuente("Otra guía ficticia");
    private static final Funcion NINEZ = new Funcion("ninez", "Niñez", true);
    private static final Funcion LOCAL = new Funcion("servicio-local", "Servicio Local", false);

    @Test
    @DisplayName("RF-13: dos horarios distintos de dos fuentes se conservan y se avisa que difieren")
    void fuentesQueDifieren() {
        Ficha ficha = ficha(null, dato(Campo.HORARIO, "8 a 12", GUIA), dato(Campo.HORARIO, "9 a 13", OTRA_GUIA));
        assertTrue(ficha.fuentesDifieren(Campo.HORARIO));
        assertEquals(2, ficha.datos().size());
    }

    @Test
    @DisplayName("No difieren si solo cambian las mayúsculas, las tildes o la puntuación")
    void mismoValorEscritoDistinto() {
        assertFalse(ficha(null, dato(Campo.HORARIO, "Miércoles, 8 a 12.", GUIA),
                dato(Campo.HORARIO, "miercoles 8 a 12", OTRA_GUIA)).fuentesDifieren(Campo.HORARIO));
    }

    @Test
    @DisplayName("Una misma fuente con dos horarios no se contradice, y varios teléfonos tampoco")
    void sinContradiccion() {
        assertFalse(ficha(null, dato(Campo.HORARIO, "8 a 12", GUIA), dato(Campo.HORARIO, "14 a 18", GUIA))
                .fuentesDifieren(Campo.HORARIO));
        assertFalse(ficha(null, dato(Campo.TELEFONO, "0230-400-0000", GUIA), dato(Campo.TELEFONO, "0230-400-0001", OTRA_GUIA))
                .fuentesDifieren(Campo.TELEFONO));
    }

    @Test
    @DisplayName("Un valor descartado no contradice al vigente")
    void descartado() {
        Dato viejo = new Dato(UUID.randomUUID(), Campo.HORARIO, "8 a 12", GUIA, new Vigencia(Estado.DESCARTADO, Optional.empty()),
                Optional.empty());
        assertFalse(ficha(null, viejo, dato(Campo.HORARIO, "9 a 13", OTRA_GUIA)).fuentesDifieren(Campo.HORARIO));
    }

    @Test
    @DisplayName("La dirección de la ficha se compara con la de cada fuente")
    void direcciones() {
        Dato segunGuia = dato(Campo.DIRECCION, "Calle Ficticia 200", GUIA);
        assertTrue(ficha("Calle Ficticia 100", segunGuia).fuentesDifieren(Campo.DIRECCION));
        assertFalse(ficha("CALLE FICTICIA 200", segunGuia).fuentesDifieren(Campo.DIRECCION));
        assertFalse(ficha(null, segunGuia).fuentesDifieren(Campo.DIRECCION));
    }

    @Test
    @DisplayName("La búsqueda por texto no mira los contactos")
    void busquedaSinContactos() {
        Ficha ficha = ficha(null, dato(Campo.TELEFONO, "0230-400-0000", GUIA));
        assertFalse(new BusquedaPorTexto("0230-400").test(ficha));
        assertTrue(new BusquedaPorTexto("sede").test(ficha));
    }

    @Test
    @DisplayName("La dirección sale de la atención principal, que es una sola y ubica a la institución")
    void atencionPrincipal() {
        Ficha base = ficha("Calle Ficticia 100");
        Atencion principal = base.atenciones().getFirst();
        Atencion anexo = atencion("Sur", "Calle Ficticia 200", false);
        assertEquals(Optional.of("Calle Ficticia 100"), con(base, anexo, principal).direccion());
        assertThrows(IllegalArgumentException.class, () -> con(base));
        assertThrows(IllegalArgumentException.class, () -> con(base, principal, atencion("Norte", null, true)));
        assertThrows(IllegalArgumentException.class, () -> con(base, atencion("Sur", null, true)));
    }

    @Test
    @DisplayName("Una sede con precisión y sin punto se rechaza")
    void precisionSinPunto() {
        assertThrows(IllegalArgumentException.class, () -> new Sede(UUID.randomUUID(), new Localidad("Norte"),
                Optional.empty(), Optional.empty(), Optional.of(Precision.FUENTE)));
        assertTrue(new Sede(UUID.randomUUID(), new Localidad("Norte"), Optional.empty(),
                Optional.of(new Coordenada(-34.4, -58.8)), Optional.empty()).precision().isEmpty());
    }

    @Test
    @DisplayName("Una cobertura sin localidades no atiende ninguna, y se distingue de una que atiende otras")
    void territorioSinInformar() {
        Localidad norte = new Localidad("Norte");
        Cobertura sinInformar = cobertura(Set.of());
        assertFalse(sinInformar.atiende(norte));
        assertFalse(sinInformar.territorioInformado());
        Cobertura delSur = cobertura(Set.of(new Localidad("Sur")));
        assertFalse(delSur.atiende(norte));
        assertTrue(delSur.territorioInformado());
        assertTrue(delSur.atiende(new Localidad("Sur")));
    }

    @Test
    @DisplayName("RF-30: las funciones de la institución son las de sus coberturas vigentes, y no puede haber otra versión")
    void funcionesDeLasCoberturas() {
        Atencion principal = atencion("Norte", null, true);
        Cobertura vigente = cobertura(principal, NINEZ, Set.of(), Estado.POR_CONFIRMAR);
        Cobertura descartada = cobertura(principal, LOCAL, Set.of(), Estado.DESCARTADO);
        Ficha ficha = conCoberturas(Set.of(NINEZ), principal, vigente, descartada);
        assertEquals(Optional.of(vigente), ficha.cobertura("ninez"));
        assertEquals(Optional.of(descartada), ficha.cobertura("servicio-local"));
        assertEquals(Optional.empty(), ficha.cobertura("otra"));
        assertThrows(IllegalArgumentException.class, () -> conCoberturas(Set.of(), principal, vigente));
        assertThrows(IllegalArgumentException.class, () -> conCoberturas(Set.of(LOCAL), principal, descartada));
        assertThrows(IllegalArgumentException.class, () -> conCoberturas(Set.of(NINEZ), principal,
                cobertura(atencion("Sur", null, false), NINEZ, Set.of(), Estado.POR_CONFIRMAR)));
    }

    @Test
    @DisplayName("Una cobertura se describe con sus localidades en orden, o dice que no están informadas")
    void descripcion() {
        assertEquals("Niñez: Norte, Sur", cobertura(Set.of(new Localidad("Sur"), new Localidad("Norte"))).descripcion());
        assertEquals("Niñez: territorio sin informar", cobertura(Set.of()).descripcion());
    }

    private static Cobertura cobertura(Set<Localidad> localidades) {
        return cobertura(atencion("Norte", null, true), NINEZ, localidades, Estado.POR_CONFIRMAR);
    }

    private static Cobertura cobertura(Atencion atencion, Funcion funcion, Set<Localidad> localidades, Estado estado) {
        return new Cobertura(UUID.randomUUID(), atencion, funcion, localidades, Optional.empty(),
                new Vigencia(estado, Optional.empty()));
    }

    private static Ficha conCoberturas(Set<Funcion> funciones, Atencion principal, Cobertura... coberturas) {
        Institucion institucion = new Institucion("a", "Sede (ficticia)", new Localidad("Norte"),
                new TipoInstitucion("Salud"), Optional.empty(), funciones, Set.of(), Map.of());
        return new Ficha(institucion, List.of(principal), List.of(), Optional.empty(), List.of(), Optional.empty(), List.of(),
                List.of(coberturas));
    }

    private static Ficha con(Ficha base, Atencion... atenciones) {
        return new Ficha(base.institucion(), List.of(atenciones), base.alias(), base.gestion(), base.fuentes(),
                base.revisada(), base.datos(), List.of());
    }

    private static Ficha ficha(String direccion, Dato... datos) {
        Institucion institucion = new Institucion("a", "Sede (ficticia)", new Localidad("Norte"),
                new TipoInstitucion("Salud"), Optional.empty(), Set.of(), Set.of(), Map.of());
        return new Ficha(institucion, List.of(atencion("Norte", direccion, true)), List.of(), Optional.empty(), List.of(),
                Optional.empty(), List.of(datos), List.of());
    }

    private static Atencion atencion(String localidad, String direccion, boolean principal) {
        return new Atencion(UUID.randomUUID(), new Sede(UUID.randomUUID(), new Localidad(localidad),
                Optional.ofNullable(direccion), Optional.empty(), Optional.empty()), principal);
    }

    private static Dato dato(Campo campo, String valor, Optional<Fuente> fuente) {
        return new Dato(UUID.randomUUID(), campo, valor, fuente, new Vigencia(Estado.POR_CONFIRMAR, Optional.empty()), Optional.empty());
    }

    private static Optional<Fuente> fuente(String nombre) {
        return Optional.of(new Fuente(nombre, Optional.empty(), Optional.empty()));
    }
}
