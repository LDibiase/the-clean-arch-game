package com.cleanarchgame.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class CombateBossFinalTest {

    private static final Barajador INVERSO = ids -> {
        List<String> copia = new ArrayList<>(ids);
        Collections.reverse(copia);
        return copia;
    };

    /** Lanza en la ronda en la que está el combate, como el jugador que tiene la pantalla al día. */
    private static ResultadoRonda lanzar(Combate combate, String hechizoId, Enemigo enemigo, Barajador barajador) {
        return combate.lanzar(combate.ronda(), hechizoId, enemigo, barajador);
    }

    private final Enemigo jefe = Fixtures.bossFinalConHechizosPropios("f");

    /** Lanza el crítico de la situación actual {@code veces} veces. */
    private void criticos(Combate combate, int veces) {
        for (int i = 0; i < veces; i++) {
            lanzar(combate, combate.situacionActual(jefe).id() + "-a", jefe, INVERSO);
        }
    }

    private Combate combateEsperandoCamino() {
        Combate combate = Combate.iniciar(jefe, 0, INVERSO);
        criticos(combate, 4);
        return combate;
    }

    @Test
    void fase_comun_solo_usa_situaciones_sin_camino() {
        Combate combate = Combate.iniciar(jefe, 0, INVERSO);

        assertThat(combate.vidaEnemigo()).isEqualTo(14);
        for (int i = 0; i < 3; i++) {
            Situacion actual = combate.situacionActual(jefe);
            assertThat(actual.camino()).isNull();
            assertThat(actual.id()).isEqualTo("f-s" + (i + 1));
            lanzar(combate, actual.id() + "-a", jefe, INVERSO);
        }
        assertThat(combate.situacionActual(jefe).id()).isEqualTo("f-s4");
    }

    @Test
    void la_fase_comun_recicla_sus_situaciones_sin_pasar_a_las_de_camino() {
        Combate combate = Combate.iniciar(jefe, 0, INVERSO);

        for (int i = 1; i <= 4; i++) {
            lanzar(combate, "f-s" + i + "-b", jefe, INVERSO);
        }

        assertThat(combate.vidaEnemigo()).isEqualTo(10);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(combate.camino()).isNull();
        assertThat(combate.situacionActual(jefe).id()).isEqualTo("f-s1");
    }

    @Test
    void al_bajar_8_de_vida_queda_esperando_camino() {
        Combate combate = combateEsperandoCamino();

        assertThat(combate.vidaEnemigo()).isEqualTo(6);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.ESPERANDO_CAMINO);
        assertThat(combate.ordenHechizos()).isEmpty();
        assertThat(combate.camino()).isNull();
    }

    @Test
    void un_critico_que_pasaria_de_6_se_recorta_a_6() {
        Combate combate = Combate.iniciar(jefe, 0, INVERSO);
        criticos(combate, 3); // vida 8
        lanzar(combate, "f-s4-b", jefe, INVERSO); // parcial: vida 7
        assertThat(combate.vidaEnemigo()).isEqualTo(7);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);

        ResultadoRonda r = lanzar(combate, combate.situacionActual(jefe).id() + "-a", jefe, INVERSO); // 7 - 2 = 5, recorta a 6

        assertThat(r.danio()).isEqualTo(1);
        assertThat(combate.vidaEnemigo()).isEqualTo(6);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.ESPERANDO_CAMINO);
    }

    @Test
    void no_se_puede_lanzar_mientras_espera_camino() {
        Combate combate = combateEsperandoCamino();

        assertThatThrownBy(() -> lanzar(combate, "f-s1-a", jefe, INVERSO))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(combate.vidaEnemigo()).isEqualTo(6);
        assertThat(combate.corazones()).isEqualTo(5);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.ESPERANDO_CAMINO);
    }

    @Test
    void no_hay_situacion_actual_mientras_espera_camino() {
        Combate combate = combateEsperandoCamino();

        assertThatThrownBy(() -> combate.situacionActual(jefe)).isInstanceOf(ReglaVioladaException.class);
    }

    @Test
    void elegir_camino_reinicia_cursor_y_usa_solo_situaciones_de_ese_camino() {
        Combate combate = combateEsperandoCamino();

        combate.elegirCamino(Camino.REFACTOR_INTERNO, jefe, INVERSO);

        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(combate.camino()).isEqualTo(Camino.REFACTOR_INTERNO);
        assertThat(combate.cursor()).isZero();
        assertThat(combate.situacionActual(jefe).id()).isEqualTo("f-REFACTOR_INTERNO-1");
        assertThat(combate.ordenHechizos()).containsExactly(
                "f-REFACTOR_INTERNO-1-c", "f-REFACTOR_INTERNO-1-b", "f-REFACTOR_INTERNO-1-a");

        lanzar(combate, "f-REFACTOR_INTERNO-1-a", jefe, INVERSO);

        assertThat(combate.situacionActual(jefe).id()).isEqualTo("f-REFACTOR_INTERNO-2");
        assertThat(combate.ordenHechizos()).containsExactly(
                "f-REFACTOR_INTERNO-2-c", "f-REFACTOR_INTERNO-2-b", "f-REFACTOR_INTERNO-2-a");
    }

    @Test
    void las_situaciones_de_camino_se_reciclan_con_modulo() {
        Combate combate = combateEsperandoCamino();
        combate.elegirCamino(Camino.ESTRANGULAR, jefe, INVERSO);

        lanzar(combate, "f-ESTRANGULAR-1-b", jefe, INVERSO);
        lanzar(combate, "f-ESTRANGULAR-2-b", jefe, INVERSO);
        lanzar(combate, "f-ESTRANGULAR-3-b", jefe, INVERSO);

        assertThat(combate.cursor()).isEqualTo(3);
        assertThat(combate.situacionActual(jefe).id()).isEqualTo("f-ESTRANGULAR-1");
    }

    @Test
    void elegir_camino_fuera_de_la_espera() {
        Combate enCurso = Combate.iniciar(jefe, 0, INVERSO);

        assertThatThrownBy(() -> enCurso.elegirCamino(Camino.ESTRANGULAR, jefe, INVERSO))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(enCurso.camino()).isNull();
        assertThat(enCurso.cursor()).isZero();

        Combate yaElegido = combateEsperandoCamino();
        yaElegido.elegirCamino(Camino.ESTRANGULAR, jefe, INVERSO);
        assertThatThrownBy(() -> yaElegido.elegirCamino(Camino.REFACTOR_INTERNO, jefe, INVERSO))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(yaElegido.camino()).isEqualTo(Camino.ESTRANGULAR);
    }

    @Test
    void elegir_camino_exige_camino_y_enemigo_del_combate() {
        Combate combate = combateEsperandoCamino();

        assertThatThrownBy(() -> combate.elegirCamino(null, jefe, INVERSO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> combate.elegirCamino(Camino.ESTRANGULAR,
                Fixtures.bossFinalConHechizosPropios("otro"), INVERSO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.ESPERANDO_CAMINO);
        assertThat(combate.camino()).isNull();
    }

    @Test
    void gana_tras_la_fase_de_camino() {
        Combate combate = combateEsperandoCamino();
        combate.elegirCamino(Camino.ESTRANGULAR, jefe, INVERSO);

        criticos(combate, 2);
        assertThat(combate.vidaEnemigo()).isEqualTo(2);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        criticos(combate, 1);

        assertThat(combate.vidaEnemigo()).isZero();
        assertThat(combate.estado()).isEqualTo(EstadoCombate.GANADO);
        assertThat(combate.camino()).isEqualTo(Camino.ESTRANGULAR);
    }

    @Test
    void los_corazones_no_se_recuperan_entre_fases() {
        Combate combate = Combate.iniciar(jefe, 0, INVERSO);
        lanzar(combate, "f-s1-c", jefe, INVERSO);
        lanzar(combate, "f-s1-c", jefe, INVERSO);
        criticos(combate, 4);
        assertThat(combate.corazones()).isEqualTo(3);

        combate.elegirCamino(Camino.ESTRANGULAR, jefe, INVERSO);

        assertThat(combate.corazones()).isEqualTo(3);
    }

    @Test
    void perder_todos_los_corazones_en_la_fase_de_camino_pierde() {
        Combate combate = combateEsperandoCamino();
        combate.elegirCamino(Camino.REFACTOR_INTERNO, jefe, INVERSO);

        for (int i = 0; i < 5; i++) {
            lanzar(combate, "f-REFACTOR_INTERNO-1-c", jefe, INVERSO);
        }

        assertThat(combate.estado()).isEqualTo(EstadoCombate.PERDIDO);
    }

    @Test
    void perder_todos_los_corazones_en_la_fase_comun_pierde() {
        Combate combate = Combate.iniciar(jefe, 0, INVERSO);

        for (int i = 0; i < 5; i++) {
            lanzar(combate, "f-s1-c", jefe, INVERSO);
        }

        assertThat(combate.estado()).isEqualTo(EstadoCombate.PERDIDO);
    }

    @Test
    void un_boss_no_final_nunca_espera_camino() {
        Enemigo boss = Fixtures.boss("b");
        Combate combate = Combate.iniciar(boss, 0, INVERSO);

        for (int i = 0; i < 4; i++) {
            lanzar(combate, "a", boss, INVERSO);
            assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        }
        assertThat(combate.vidaEnemigo()).isEqualTo(2);
        lanzar(combate, "a", boss, INVERSO);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.GANADO);
    }

    @Test
    void un_menor_nunca_espera_camino() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);

        lanzar(combate, "a", menor, INVERSO);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        lanzar(combate, "a", menor, INVERSO);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.GANADO);
    }

    @Test
    void rehidratar_conserva_la_espera_de_camino_y_la_fase_de_camino() {
        Combate esperando = Combate.rehidratar("f", 6, 4, 4, 5, List.of(), null, EstadoCombate.ESPERANDO_CAMINO);
        assertThat(esperando.estado()).isEqualTo(EstadoCombate.ESPERANDO_CAMINO);
        assertThat(esperando.ordenHechizos()).isEmpty();
        esperando.elegirCamino(Camino.ESTRANGULAR, jefe, INVERSO);
        assertThat(esperando.corazones()).isEqualTo(4);

        Combate enCamino = Combate.rehidratar("f", 4, 5, 1, 7,
                List.of("f-REFACTOR_INTERNO-2-a", "f-REFACTOR_INTERNO-2-b", "f-REFACTOR_INTERNO-2-c"),
                Camino.REFACTOR_INTERNO, EstadoCombate.EN_CURSO);
        assertThat(enCamino.situacionActual(jefe).id()).isEqualTo("f-REFACTOR_INTERNO-2");
        lanzar(enCamino, "f-REFACTOR_INTERNO-2-a", jefe, INVERSO);
        assertThat(enCamino.vidaEnemigo()).isEqualTo(2);
        assertThat(enCamino.camino()).isEqualTo(Camino.REFACTOR_INTERNO);
    }
}
