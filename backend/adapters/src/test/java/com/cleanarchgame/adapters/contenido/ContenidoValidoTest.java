package com.cleanarchgame.adapters.contenido;

import static com.cleanarchgame.domain.Efectividad.CRITICO;
import static com.cleanarchgame.domain.Efectividad.ERROR;
import static org.assertj.core.api.Assertions.assertThat;

import com.cleanarchgame.domain.Camino;
import com.cleanarchgame.domain.Enemigo;
import com.cleanarchgame.domain.Hechizo;
import com.cleanarchgame.domain.Situacion;
import com.cleanarchgame.domain.TipoEnemigo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Revisa el contenido real del juego: todos los {@code calabozo-*.yaml} que haya. Las cantidades
 * mínimas y los campos obligatorios ya los exige el dominio al cargar; acá van las reglas de la
 * guía de contenido que se pueden comprobar sin leer.
 */
class ContenidoValidoTest {

    private static final int MAX_LINEAS = 15;
    private static final int MAX_COLUMNAS = 50;

    private static final CalabozoYamlRepository CONTENIDO = new CalabozoYamlRepository();

    static IntStream calabozos() {
        return IntStream.rangeClosed(1, CONTENIDO.cantidad());
    }

    @ParameterizedTest(name = "calabozo {0}")
    @MethodSource("calabozos")
    void codigo_respeta_15_lineas_y_50_columnas(int numero) {
        List<String> problemas = new ArrayList<>();
        for (Situacion situacion : situacionesDe(numero)) {
            problemas.addAll(problemasDeFormato(situacion.id() + " codigo", situacion.codigo()));
            problemas.addAll(problemasDeFormato(situacion.id() + " codigoArreglado", situacion.codigoArreglado()));
        }
        assertThat(problemas).isEmpty();
    }

    @ParameterizedTest(name = "calabozo {0}")
    @MethodSource("calabozos")
    void explicaciones_no_vacias(int numero) {
        for (Situacion situacion : situacionesDe(numero)) {
            for (Hechizo hechizo : situacion.hechizos()) {
                assertThat(hechizo.explicacion()).as(situacion.id() + "/" + hechizo.id()).isNotBlank();
            }
        }
    }

    @Test
    void ids_unicos_en_todo_el_juego() {
        List<String> enemigos = todosLosEnemigos().map(Enemigo::id).toList();
        List<String> situaciones = todosLosEnemigos()
                .flatMap(enemigo -> enemigo.situaciones().stream())
                .map(Situacion::id)
                .toList();

        assertThat(enemigos).doesNotHaveDuplicates();
        assertThat(situaciones).doesNotHaveDuplicates();
    }

    @ParameterizedTest(name = "calabozo {0}")
    @MethodSource("calabozos")
    void critico_tiene_codigo_arreglado(int numero) {
        for (Situacion situacion : situacionesDe(numero)) {
            assertThat(situacion.hechizos()).as(situacion.id()).anyMatch(h -> h.efectividad() == CRITICO);
            assertThat(situacion.codigoArreglado()).as(situacion.id())
                    .isNotBlank()
                    .isNotEqualTo(situacion.codigo());
        }
    }

    /**
     * La persistencia guarda los ids de enemigos y de hechizos separados por coma: con esta forma (minúsculas, dígitos
     * y guiones) ninguno puede traer una.
     */
    @ParameterizedTest(name = "calabozo {0}")
    @MethodSource("calabozos")
    void ids_siguen_la_convencion(int numero) {
        for (Enemigo enemigo : CONTENIDO.buscar(numero).enemigos()) {
            assertThat(enemigo.id()).startsWith("c" + numero + "-").matches("c\\d+-[a-z0-9-]+");
            List<Situacion> situaciones = enemigo.situaciones();
            for (int i = 0; i < situaciones.size(); i++) {
                Situacion situacion = situaciones.get(i);
                assertThat(situacion.id()).isEqualTo(enemigo.id() + "-" + (i + 1)).matches("c\\d+-[a-z0-9-]+-\\d+");
                for (Hechizo hechizo : situacion.hechizos()) {
                    assertThat(hechizo.id()).as(situacion.id()).matches("[a-z]");
                }
            }
        }
    }

    @ParameterizedTest(name = "calabozo {0}")
    @MethodSource("calabozos")
    void el_critico_no_cae_siempre_en_la_misma_letra(int numero) {
        for (Enemigo enemigo : CONTENIDO.buscar(numero).enemigos()) {
            Set<String> letras = enemigo.situaciones().stream()
                    .flatMap(situacion -> criticos(situacion).stream())
                    .map(Hechizo::id)
                    .collect(Collectors.toSet());
            assertThat(letras).as(enemigo.id()).hasSizeGreaterThan(1);
        }
    }

    /** Las situaciones se juegan en orden y se reciclan, así que la última también precede a la primera. */
    @ParameterizedTest(name = "calabozo {0}")
    @MethodSource("calabozos")
    void situaciones_consecutivas_no_repiten_el_hechizo_critico(int numero) {
        for (Enemigo enemigo : CONTENIDO.buscar(numero).enemigos()) {
            for (List<Situacion> tanda : tandasQueSeJueganSeguidas(enemigo)) {
                for (int i = 0; i < tanda.size(); i++) {
                    Situacion actual = tanda.get(i);
                    Situacion siguiente = tanda.get((i + 1) % tanda.size());
                    assertThat(nombres(criticos(actual)))
                            .as(actual.id() + " y " + siguiente.id())
                            .doesNotContainAnyElementsOf(nombres(criticos(siguiente)));
                }
            }
        }
    }

    static Stream<Arguments> enemigosDelJuego() {
        return todosLosEnemigos().map(enemigo -> Arguments.of(enemigo.id(), enemigo));
    }

    /**
     * Elegir sin leer, siempre el hechizo de nombre más corto o siempre el de nombre más largo, no puede vencer a un
     * enemigo sin perder un corazón: cada estrategia tiene que lanzar algún ERROR antes de que el enemigo caiga. Se
     * juega como el combate: situaciones en orden y recicladas; en el boss final, la fase común y después cada camino.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("enemigosDelJuego")
    void ningun_enemigo_se_vence_eligiendo_por_longitud(String id, Enemigo enemigo) {
        List<String> vencidoACiegas = new ArrayList<>();
        for (boolean elMasLargo : new boolean[] {false, true}) {
            for (Camino camino : caminosDelCombate(enemigo)) {
                if (!lanzaAlgunError(enemigo, camino, elMasLargo)) {
                    vencidoACiegas.add("siempre el nombre más " + (elMasLargo ? "largo" : "corto")
                            + (camino == null ? "" : " por " + camino));
                }
            }
        }
        assertThat(vencidoACiegas).as(id + " se vence sin perder un corazón eligiendo").isEmpty();
    }

    /** Sin camino para los enemigos comunes; cada camino por separado para el boss final. */
    private static List<Camino> caminosDelCombate(Enemigo enemigo) {
        return enemigo.tipo() == TipoEnemigo.BOSS_FINAL ? List.of(Camino.values()) : Collections.<Camino>singletonList(null);
    }

    private static boolean lanzaAlgunError(Enemigo enemigo, Camino camino, boolean elMasLargo) {
        int vidaFaseComun = enemigo.tipo().vidaFaseComun();
        return lanzaAlgunError(enemigo.situacionesDe(null), vidaFaseComun, elMasLargo)
                || (camino != null && lanzaAlgunError(enemigo.situacionesDe(camino),
                        enemigo.tipo().vida() - vidaFaseComun, elMasLargo));
    }

    private static boolean lanzaAlgunError(List<Situacion> situaciones, int vida, boolean elMasLargo) {
        int danio = 0;
        for (int ronda = 0; danio < vida; ronda++) {
            Hechizo elegido = elegirSinLeer(situaciones.get(ronda % situaciones.size()), elMasLargo);
            if (elegido.efectividad() == ERROR) {
                return true;
            }
            danio += elegido.efectividad().danio();
        }
        return false;
    }

    /**
     * El de nombre más corto (o más largo). El jugador ve los hechizos barajados, así que el orden del YAML no
     * desempata: entre los empatados se juega el mejor para el jugador (CRITICO, después PARCIAL, después ERROR).
     */
    private static Hechizo elegirSinLeer(Situacion situacion, boolean elMasLargo) {
        Hechizo elegido = situacion.hechizos().getFirst();
        for (Hechizo hechizo : situacion.hechizos()) {
            int diferencia = hechizo.nombre().length() - elegido.nombre().length();
            boolean masExtremo = elMasLargo ? diferencia > 0 : diferencia < 0;
            boolean empataYEsMejor = diferencia == 0 && hechizo.efectividad().danio() > elegido.efectividad().danio();
            if (masExtremo || empataYEsMejor) {
                elegido = hechizo;
            }
        }
        return elegido;
    }

    /** Todo lo que no entra en la pantalla de un celular, para verlo de una vez y no de a uno. */
    private static List<String> problemasDeFormato(String donde, String codigo) {
        List<String> problemas = new ArrayList<>();
        List<String> lineas = codigo.lines().toList();
        if (lineas.size() > MAX_LINEAS) {
            problemas.add(donde + ": " + lineas.size() + " líneas");
        }
        for (String linea : lineas) {
            if (linea.contains("\t")) {
                problemas.add(donde + ": tabulador en «" + linea + "»");
            }
            if (linea.length() > MAX_COLUMNAS) {
                problemas.add(donde + ": " + linea.length() + " columnas en «" + linea + "»");
            }
        }
        return problemas;
    }

    private static List<Situacion> situacionesDe(int numero) {
        return CONTENIDO.buscar(numero).enemigos().stream()
                .flatMap(enemigo -> enemigo.situaciones().stream())
                .toList();
    }

    private static Stream<Enemigo> todosLosEnemigos() {
        return calabozos().boxed().flatMap(numero -> CONTENIDO.buscar(numero).enemigos().stream());
    }

    /** Las comunes por un lado y las de cada camino por otro: así las recorre el combate. */
    private static List<List<Situacion>> tandasQueSeJueganSeguidas(Enemigo enemigo) {
        List<List<Situacion>> tandas = new ArrayList<>();
        tandas.add(enemigo.situacionesDe(null));
        for (Camino camino : Camino.values()) {
            tandas.add(enemigo.situacionesDe(camino));
        }
        tandas.removeIf(tanda -> tanda.size() < 2);
        return tandas;
    }

    private static List<Hechizo> criticos(Situacion situacion) {
        return situacion.hechizos().stream().filter(h -> h.efectividad() == CRITICO).toList();
    }

    private static List<String> nombres(List<Hechizo> hechizos) {
        return hechizos.stream().map(Hechizo::nombre).toList();
    }
}
