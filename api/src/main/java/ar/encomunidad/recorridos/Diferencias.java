package ar.encomunidad.recorridos;

import static java.util.stream.Collectors.toMap;

import ar.encomunidad.directorio.Fuente;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Qué cambió entre dos versiones de la misma situación.
 *
 * @param fuente            si cambió, las dos
 * @param pasos             solo los que cambiaron, en el orden de la versión nueva. Los quitados van al final
 * @param cuidadosNuevos    un cuidado corregido figura como quitado y como nuevo: no tienen clave, y son una frase
 * @param cuidadosQuitados  el orden de los cuidados no importa y no se compara
 */
public record Diferencias(Optional<DeFuente> fuente, List<DePaso> pasos, List<Cuidado> cuidadosNuevos,
        List<Cuidado> cuidadosQuitados) {

    public enum Que { NUEVO, QUITADO, CAMBIADO, MOVIDO }

    public record DeFuente(Fuente antes, Fuente despues) {
    }

    /**
     * @param que puede ser más de una: un paso se puede cambiar y mover
     * @param antes vacío si es nuevo
     * @param despues vacío si se quitó
     */
    public record DePaso(Set<Que> que, Optional<Paso> antes, Optional<Paso> despues) {
    }

    public static Diferencias entre(Recorrido antes, Recorrido despues) {
        if (!antes.situacion().codigo().equals(despues.situacion().codigo())) {
            throw RecorridoRechazado.invalido("Solo se comparan versiones de la misma situación.");
        }
        Map<UUID, Paso> anteriores = antes.pasos().stream().collect(toMap(Paso::clave, Function.identity()));
        Set<UUID> enSuLugar = enElMismoOrden(antes.pasos(), despues.pasos());
        List<DePaso> pasos = new ArrayList<>();
        for (Paso paso : despues.pasos()) {
            Paso anterior = anteriores.remove(paso.clave());
            Set<Que> que = EnumSet.noneOf(Que.class);
            if (anterior == null) {
                que.add(Que.NUEVO);
            } else {
                if (!paso.diceLoMismoQue(anterior)) {
                    que.add(Que.CAMBIADO);
                }
                if (!enSuLugar.contains(paso.clave())) {
                    que.add(Que.MOVIDO);
                }
            }
            if (!que.isEmpty()) {
                pasos.add(new DePaso(que, Optional.ofNullable(anterior), Optional.of(paso)));
            }
        }
        antes.pasos().stream().filter(p -> anteriores.containsKey(p.clave()))
                .forEach(p -> pasos.add(new DePaso(EnumSet.of(Que.QUITADO), Optional.of(p), Optional.empty())));
        return new Diferencias(
                antes.fuente().equals(despues.fuente()) ? Optional.empty()
                        : Optional.of(new DeFuente(antes.fuente(), despues.fuente())),
                pasos, sin(despues.cuidados(), antes.cuidados()), sin(antes.cuidados(), despues.cuidados()));
    }

    /**
     * La mayor cantidad de pasos que siguen en el mismo orden entre sí: los demás son los que se movieron. Comparar el número
     * no alcanza, porque un paso nuevo al principio corre a todos.
     */
    private static Set<UUID> enElMismoOrden(List<Paso> antes, List<Paso> despues) {
        List<UUID> claves = antes.stream().map(Paso::clave).toList();
        List<Integer> lugares = despues.stream().map(p -> claves.indexOf(p.clave())).filter(i -> i >= 0).toList();
        List<List<Integer>> hasta = new ArrayList<>();
        for (int i = 0; i < lugares.size(); i++) {
            List<Integer> mejor = List.of();
            for (int j = 0; j < i; j++) {
                if (lugares.get(j) < lugares.get(i) && hasta.get(j).size() > mejor.size()) {
                    mejor = hasta.get(j);
                }
            }
            List<Integer> con = new ArrayList<>(mejor);
            con.add(lugares.get(i));
            hasta.add(con);
        }
        List<Integer> mayor = hasta.isEmpty() ? List.of()
                : Collections.max(hasta, (a, b) -> Integer.compare(a.size(), b.size()));
        Set<UUID> quietos = new HashSet<>();
        mayor.forEach(i -> quietos.add(claves.get(i)));
        return quietos;
    }

    private static List<Cuidado> sin(List<Cuidado> estos, List<Cuidado> otros) {
        return estos.stream().filter(c -> !otros.contains(c)).toList();
    }

    public Diferencias {
        Objects.requireNonNull(fuente, "fuente");
        pasos = List.copyOf(pasos);
        cuidadosNuevos = List.copyOf(cuidadosNuevos);
        cuidadosQuitados = List.copyOf(cuidadosQuitados);
    }
}
