package com.cleanarchgame.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class CombateTest {

    private static final Barajador INVERSO = ids -> {
        List<String> copia = new ArrayList<>(ids);
        Collections.reverse(copia);
        return copia;
    };

    @Test
    void inicia_con_5_corazones_y_vida_completa() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, INVERSO);

        assertThat(combate.corazones()).isEqualTo(5);
        assertThat(combate.vidaEnemigo()).isEqualTo(4);
        assertThat(combate.cursor()).isZero();
        assertThat(combate.camino()).isNull();
        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(combate.ordenHechizos()).containsExactly("c", "b", "a");
        assertThat(combate.situacionActual(menor).id()).isEqualTo("m-s1");
    }

    @Test
    void critico_quita_2_y_avanza_de_situacion() {
        Enemigo boss = Fixtures.boss("b");
        Combate combate = Combate.iniciar(boss, INVERSO);

        ResultadoRonda r = combate.lanzar("a", boss, INVERSO);

        assertThat(r.efectividad()).isEqualTo(Efectividad.CRITICO);
        assertThat(r.danio()).isEqualTo(2);
        assertThat(r.codigoArreglado()).isEqualTo("codigo arreglado b-s1");
        assertThat(combate.vidaEnemigo()).isEqualTo(8);
        assertThat(combate.cursor()).isEqualTo(1);
        assertThat(combate.situacionActual(boss).id()).isEqualTo("b-s2");
        assertThat(combate.corazones()).isEqualTo(5);
    }

    @Test
    void parcial_quita_1_y_avanza_de_situacion() {
        Enemigo boss = Fixtures.boss("b");
        Combate combate = Combate.iniciar(boss, INVERSO);

        ResultadoRonda r = combate.lanzar("b", boss, INVERSO);

        assertThat(r.efectividad()).isEqualTo(Efectividad.PARCIAL);
        assertThat(r.danio()).isEqualTo(1);
        assertThat(r.codigoArreglado()).isNotNull();
        assertThat(combate.vidaEnemigo()).isEqualTo(9);
        assertThat(combate.cursor()).isEqualTo(1);
        assertThat(combate.situacionActual(boss).id()).isEqualTo("b-s2");
    }

    @Test
    void al_avanzar_el_orden_corresponde_a_la_nueva_situacion() {
        Enemigo menor = Fixtures.menorConHechizosPropios("m");
        Combate combate = Combate.iniciar(menor, INVERSO);
        assertThat(combate.ordenHechizos()).containsExactly("m-s1-c", "m-s1-b", "m-s1-a");

        combate.lanzar("m-s1-b", menor, INVERSO);
        assertThat(combate.ordenHechizos()).containsExactly("m-s2-c", "m-s2-b", "m-s2-a");

        combate.lanzar("m-s2-a", menor, INVERSO);
        assertThat(combate.ordenHechizos()).containsExactly("m-s3-c", "m-s3-b", "m-s3-a");
    }

    @Test
    void error_quita_un_corazon_no_avanza_y_rebaraja() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, INVERSO);
        Situacion antes = combate.situacionActual(menor);
        List<String> ordenAntes = combate.ordenHechizos();

        ResultadoRonda r = combate.lanzar("c", menor, INVERSO);

        assertThat(r.efectividad()).isEqualTo(Efectividad.ERROR);
        assertThat(r.danio()).isZero();
        assertThat(r.codigoArreglado()).isNull();
        assertThat(combate.corazones()).isEqualTo(4);
        assertThat(combate.vidaEnemigo()).isEqualTo(4);
        assertThat(combate.situacionActual(menor)).isEqualTo(antes);
        assertThat(combate.ordenHechizos()).isNotEqualTo(ordenAntes);
        assertThat(combate.ordenHechizos()).containsExactlyInAnyOrder("a", "b", "c");
    }

    @Test
    void gana_cuando_la_vida_llega_a_cero() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, INVERSO);

        combate.lanzar("a", menor, INVERSO);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        combate.lanzar("a", menor, INVERSO);

        assertThat(combate.estado()).isEqualTo(EstadoCombate.GANADO);
        assertThat(combate.vidaEnemigo()).isZero();
    }

    @Test
    void la_vida_nunca_es_negativa() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, INVERSO);
        combate.lanzar("b", menor, INVERSO);
        combate.lanzar("b", menor, INVERSO);
        combate.lanzar("b", menor, INVERSO);
        ResultadoRonda ultimo = combate.lanzar("a", menor, INVERSO);

        assertThat(combate.vidaEnemigo()).isZero();
        assertThat(combate.estado()).isEqualTo(EstadoCombate.GANADO);
        assertThat(ultimo.danio()).isEqualTo(1); // un crítico con 1 de vida solo quita 1
    }

    @Test
    void pierde_al_quedarse_sin_corazones() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, INVERSO);

        for (int i = 0; i < 4; i++) {
            combate.lanzar("c", menor, INVERSO);
            assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        }
        combate.lanzar("c", menor, INVERSO);

        assertThat(combate.corazones()).isZero();
        assertThat(combate.estado()).isEqualTo(EstadoCombate.PERDIDO);
    }

    @Test
    void recicla_situaciones_si_se_agotan() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, INVERSO);

        combate.lanzar("b", menor, INVERSO);
        combate.lanzar("b", menor, INVERSO);
        combate.lanzar("b", menor, INVERSO);

        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(combate.cursor()).isEqualTo(3);
        assertThat(combate.situacionActual(menor).id()).isEqualTo("m-s1");
    }

    @Test
    void no_se_puede_lanzar_en_combate_terminado() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, INVERSO);
        combate.lanzar("a", menor, INVERSO);
        combate.lanzar("a", menor, INVERSO);
        int cursor = combate.cursor();
        List<String> orden = combate.ordenHechizos();

        assertThatThrownBy(() -> combate.lanzar("a", menor, INVERSO)).isInstanceOf(ReglaVioladaException.class);

        assertThat(combate.estado()).isEqualTo(EstadoCombate.GANADO);
        assertThat(combate.vidaEnemigo()).isZero();
        assertThat(combate.cursor()).isEqualTo(cursor);
        assertThat(combate.corazones()).isEqualTo(5);
        assertThat(combate.ordenHechizos()).isEqualTo(orden);
    }

    @Test
    void hechizo_ajeno_a_la_situacion_actual() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, INVERSO);
        List<String> orden = combate.ordenHechizos();

        assertThatThrownBy(() -> combate.lanzar("zzz", menor, INVERSO)).isInstanceOf(ReglaVioladaException.class);

        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(combate.vidaEnemigo()).isEqualTo(4);
        assertThat(combate.corazones()).isEqualTo(5);
        assertThat(combate.cursor()).isZero();
        assertThat(combate.ordenHechizos()).isEqualTo(orden);
    }

    @Test
    void enemigo_distinto_al_del_combate_es_rechazado() {
        Combate combate = Combate.iniciar(Fixtures.menor("m"), INVERSO);
        Enemigo otro = Fixtures.menor("otro");

        assertThatThrownBy(() -> combate.situacionActual(otro)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> combate.lanzar("a", otro, INVERSO)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rehidratar_conserva_situacion_y_orden() {
        Enemigo boss = Fixtures.boss("b");
        List<String> orden = new ArrayList<>(List.of("b", "c", "a"));

        Combate combate = Combate.rehidratar("b", 7, 3, 2, orden, null, EstadoCombate.EN_CURSO);
        orden.clear();

        assertThat(combate.enemigoId()).isEqualTo("b");
        assertThat(combate.vidaEnemigo()).isEqualTo(7);
        assertThat(combate.corazones()).isEqualTo(3);
        assertThat(combate.cursor()).isEqualTo(2);
        assertThat(combate.ordenHechizos()).containsExactly("b", "c", "a");
        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(combate.situacionActual(boss).id()).isEqualTo("b-s3");
    }
}
