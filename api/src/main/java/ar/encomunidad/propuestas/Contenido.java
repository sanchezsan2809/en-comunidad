package ar.encomunidad.propuestas;

import ar.encomunidad.directorio.Atributo;
import ar.encomunidad.directorio.Campo;
import ar.encomunidad.directorio.Cobertura;
import ar.encomunidad.directorio.Ficha;
import ar.encomunidad.red.Localidad;
import ar.encomunidad.red.TipoInstitucion;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Qué se propone. Cada caso comprueba su forma; que exista lo que señala lo comprueba {@link EnvioDePropuestas}. */
public sealed interface Contenido {

    /** Los que se pueden proponer. Las funciones se editan aparte y las notas son de quien revisa. */
    Set<Campo> CAMPOS = Set.copyOf(EnumSet.of(Campo.TELEFONO, Campo.CORREO, Campo.INSTAGRAM, Campo.CONTACTO,
            Campo.HORARIO, Campo.DIRECCION, Campo.ACLARACION_DE_SEDE, Campo.POBLACION, Campo.ACTIVIDADES));

    /** Si habla de lo mismo que el otro: al responder se puede corregir lo propuesto, no cambiar de tema. */
    boolean mismoTema(Contenido otro);

    /**
     * Una institución que no está. No lleva coordenadas: se la publica con la ubicación pendiente.
     *
     * @param cobertura la función que cumple. Vacía si no se sabe o no cumple ninguna
     */
    record Alta(String nombre, Localidad localidad, TipoInstitucion tipo, Optional<String> direccion,
            Map<Campo, String> datos, Optional<CambioDeCobertura> cobertura) implements Contenido {

        public Alta {
            nombre = Texto.corto("el nombre", nombre);
            direccion = Texto.opcional("la dirección", direccion);
            Map<Campo, String> revisados = new EnumMap<>(Campo.class);
            datos.forEach((campo, valor) -> {
                if (campo == Campo.DIRECCION) {
                    throw PropuestaRechazada.invalida("La dirección va aparte de los demás datos.");
                }
                revisados.put(proponible(campo), Texto.de(campo, valor));
            });
            datos = Map.copyOf(revisados);
            if (cobertura.filter(CambioDeCobertura::retira).isPresent()) {
                throw PropuestaRechazada.invalida("Una institución nueva todavía no cumple funciones que se puedan retirar.");
            }
        }

        @Override
        public boolean mismoTema(Contenido otro) {
            return otro instanceof Alta;
        }
    }

    /** @param reemplazaA el dato que deja de valer. Vacío si se suma a los que hay */
    record CorreccionDeDato(Campo campo, String valor, Optional<UUID> reemplazaA) implements Contenido {

        public CorreccionDeDato {
            valor = Texto.de(proponible(campo), valor);
        }

        @Override
        public boolean mismoTema(Contenido otro) {
            return otro instanceof CorreccionDeDato d && d.campo == campo && d.reemplazaA.equals(reemplazaA);
        }
    }

    record CorreccionDeAtributo(Atributo atributo, String valor) implements Contenido {

        public CorreccionDeAtributo {
            if (atributo == null) {
                throw PropuestaRechazada.invalida("Falta elegir qué se corrige.");
            }
            valor = Texto.corto("el valor", valor);
        }

        @Override
        public boolean mismoTema(Contenido otro) {
            return otro instanceof CorreccionDeAtributo a && a.atributo == atributo;
        }
    }

    /** «Este contacto no funciona». */
    record AvisoDeDato(UUID dato) implements Contenido {

        public AvisoDeDato {
            if (dato == null) {
                throw PropuestaRechazada.invalida("Falta indicar qué dato no funciona.");
            }
        }

        @Override
        public boolean mismoTema(Contenido otro) {
            return equals(otro);
        }
    }

    /**
     * Que la institución cumple una función, con su territorio, o que dejó de cumplirla. Es sobre su atención principal.
     *
     * @param funcion     código de la función
     * @param localidades las que atiende. Vacías si no se sabe: no significa «todo Pilar»
     */
    record CambioDeCobertura(String funcion, Set<Localidad> localidades, boolean retira) implements Contenido {

        public CambioDeCobertura {
            if (funcion == null || funcion.isBlank()) {
                throw PropuestaRechazada.invalida("Falta elegir la función.");
            }
            localidades = Set.copyOf(localidades);
            if (retira && !localidades.isEmpty()) {
                throw PropuestaRechazada.invalida("Si deja de cumplir la función, no lleva localidades.");
            }
        }

        @Override
        public boolean mismoTema(Contenido otro) {
            return otro instanceof CambioDeCobertura c && c.funcion.equals(funcion) && c.retira == retira;
        }

        /** La que tiene hoy la ficha. Vacía si no cumple esa función. */
        Optional<Cobertura> actual(Ficha ficha) {
            return ficha.cobertura(funcion).filter(Cobertura::estaVigente);
        }
    }

    /** Tenía datos de una persona. Se sabe que existió, no qué decía (ADR 14). */
    record Borrado() implements Contenido {

        @Override
        public boolean mismoTema(Contenido otro) {
            return false;
        }
    }

    private static Campo proponible(Campo campo) {
        if (campo == null || !CAMPOS.contains(campo)) {
            throw PropuestaRechazada.invalida("Ese dato no se puede proponer.");
        }
        return campo;
    }
}
