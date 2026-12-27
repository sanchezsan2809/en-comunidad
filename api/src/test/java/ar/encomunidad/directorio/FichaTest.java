package ar.encomunidad.directorio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.encomunidad.directorio.Vigencia.Estado;
import ar.encomunidad.red.Institucion;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.TipoInstitucion;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FichaTest {

    private static final Optional<Fuente> GUIA = fuente("Guía ficticia");
    private static final Optional<Fuente> OTRA_GUIA = fuente("Otra guía ficticia");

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
        Dato viejo = new Dato(Campo.HORARIO, "8 a 12", GUIA, new Vigencia(Estado.DESCARTADO, Optional.empty()),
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

    private static Ficha ficha(String direccion, Dato... datos) {
        Institucion institucion = new Institucion("a", "Sede (ficticia)", new Localidad("Norte"),
                new TipoInstitucion("Salud"), Optional.empty(), Optional.empty(), Set.of(), Map.of());
        return new Ficha(institucion, Optional.ofNullable(direccion), List.of(), Optional.empty(), Optional.empty(),
                List.of(), Optional.empty(), List.of(datos));
    }

    private static Dato dato(Campo campo, String valor, Optional<Fuente> fuente) {
        return new Dato(campo, valor, fuente, new Vigencia(Estado.POR_CONFIRMAR, Optional.empty()), Optional.empty());
    }

    private static Optional<Fuente> fuente(String nombre) {
        return Optional.of(new Fuente(nombre, Optional.empty(), Optional.empty()));
    }
}
