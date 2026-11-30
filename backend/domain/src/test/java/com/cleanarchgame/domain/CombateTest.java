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

    /** Lanza en la ronda en la que está el combate, como el jugador que tiene la pantalla al día. */
    private static ResultadoRonda lanzar(Combate combate, String hechizoId, Enemigo enemigo, Barajador barajador) {
        return combate.lanzar(combate.ronda(), hechizoId, enemigo, barajador);
    }

    @Test
    void inicia_con_5_corazones_y_vida_completa() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);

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
        Combate combate = Combate.iniciar(boss, 0, INVERSO);

        ResultadoRonda r = lanzar(combate, "a", boss, INVERSO);

        assertThat(r.efectividad()).isEqualTo(Efectividad.CRITICO);
        assertThat(r.danio()).isEqualTo(2);
        assertThat(r.codigoArreglado()).isEqualTo("codigo arreglado b-s1");
        assertThat(combate.vidaEnemigo()).isEqualTo(8);
        assertThat(combate.cursor()).isEqualTo(1);
        assertThat(combate.situacionActual(boss).id()).isEqualTo("b-s2");
        assertThat(combate.corazones()).isEqualTo(5);
    }

    @Test
    void el_resultado_trae_la_situacion_y_el_hechizo_lanzados() {
        Enemigo boss = Fixtures.boss("b");
        Combate combate = Combate.iniciar(boss, 0, INVERSO);

        ResultadoRonda r = lanzar(combate, "b", boss, INVERSO);

        assertThat(r.situacionId()).isEqualTo("b-s1");
        assertThat(r.hechizoId()).isEqualTo("b");
    }

    @Test
    void el_resultado_de_un_error_tambien_trae_la_situacion_y_el_hechizo() {
        Enemigo boss = Fixtures.boss("b");
        Combate combate = Combate.iniciar(boss, 0, INVERSO);

        ResultadoRonda r = lanzar(combate, "c", boss, INVERSO);

        assertThat(r.efectividad()).isEqualTo(Efectividad.ERROR);
        assertThat(r.situacionId()).isEqualTo("b-s1");
        assertThat(r.hechizoId()).isEqualTo("c");
    }

    @Test
    void parcial_quita_1_y_avanza_de_situacion() {
        Enemigo boss = Fixtures.boss("b");
        Combate combate = Combate.iniciar(boss, 0, INVERSO);

        ResultadoRonda r = lanzar(combate, "b", boss, INVERSO);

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
        Combate combate = Combate.iniciar(menor, 0, INVERSO);
        assertThat(combate.ordenHechizos()).containsExactly("m-s1-c", "m-s1-b", "m-s1-a");

        lanzar(combate, "m-s1-b", menor, INVERSO);
        assertThat(combate.ordenHechizos()).containsExactly("m-s2-c", "m-s2-b", "m-s2-a");

        lanzar(combate, "m-s2-a", menor, INVERSO);
        assertThat(combate.ordenHechizos()).containsExactly("m-s3-c", "m-s3-b", "m-s3-a");
    }

    @Test
    void error_quita_un_corazon_no_avanza_y_rebaraja() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);
        Situacion antes = combate.situacionActual(menor);
        List<String> ordenAntes = combate.ordenHechizos();

        ResultadoRonda r = lanzar(combate, "c", menor, INVERSO);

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
        Combate combate = Combate.iniciar(menor, 0, INVERSO);

        lanzar(combate, "a", menor, INVERSO);
        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        lanzar(combate, "a", menor, INVERSO);

        assertThat(combate.estado()).isEqualTo(EstadoCombate.GANADO);
        assertThat(combate.vidaEnemigo()).isZero();
    }

    @Test
    void la_vida_nunca_es_negativa() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);
        lanzar(combate, "b", menor, INVERSO);
        lanzar(combate, "b", menor, INVERSO);
        lanzar(combate, "b", menor, INVERSO);
        ResultadoRonda ultimo = lanzar(combate, "a", menor, INVERSO);

        assertThat(combate.vidaEnemigo()).isZero();
        assertThat(combate.estado()).isEqualTo(EstadoCombate.GANADO);
        assertThat(ultimo.danio()).isEqualTo(1); // un crítico con 1 de vida solo quita 1
    }

    @Test
    void pierde_al_quedarse_sin_corazones() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);

        for (int i = 0; i < 4; i++) {
            lanzar(combate, "c", menor, INVERSO);
            assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        }
        lanzar(combate, "c", menor, INVERSO);

        assertThat(combate.corazones()).isZero();
        assertThat(combate.estado()).isEqualTo(EstadoCombate.PERDIDO);
    }

    @Test
    void recicla_situaciones_si_se_agotan() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);

        lanzar(combate, "b", menor, INVERSO);
        lanzar(combate, "b", menor, INVERSO);
        lanzar(combate, "b", menor, INVERSO);

        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(combate.cursor()).isEqualTo(3);
        assertThat(combate.situacionActual(menor).id()).isEqualTo("m-s1");
    }

    @Test
    void no_se_puede_lanzar_en_combate_terminado() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);
        lanzar(combate, "a", menor, INVERSO);
        lanzar(combate, "a", menor, INVERSO);
        int cursor = combate.cursor();
        List<String> orden = combate.ordenHechizos();

        assertThatThrownBy(() -> lanzar(combate, "a", menor, INVERSO)).isInstanceOf(ReglaVioladaException.class);

        assertThat(combate.estado()).isEqualTo(EstadoCombate.GANADO);
        assertThat(combate.vidaEnemigo()).isZero();
        assertThat(combate.cursor()).isEqualTo(cursor);
        assertThat(combate.corazones()).isEqualTo(5);
        assertThat(combate.ordenHechizos()).isEqualTo(orden);
    }

    @Test
    void hechizo_ajeno_a_la_situacion_actual() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);
        List<String> orden = combate.ordenHechizos();

        assertThatThrownBy(() -> lanzar(combate, "zzz", menor, INVERSO)).isInstanceOf(ReglaVioladaException.class);

        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(combate.vidaEnemigo()).isEqualTo(4);
        assertThat(combate.corazones()).isEqualTo(5);
        assertThat(combate.cursor()).isZero();
        assertThat(combate.ordenHechizos()).isEqualTo(orden);
    }

    @Test
    void enemigo_distinto_al_del_combate_es_rechazado() {
        Combate combate = Combate.iniciar(Fixtures.menor("m"), 0, INVERSO);
        Enemigo otro = Fixtures.menor("otro");

        assertThatThrownBy(() -> combate.situacionActual(otro)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> lanzar(combate, "a", otro, INVERSO)).isInstanceOf(IllegalArgumentException.class);
    }

    // ---- rondas: un lanzamiento vale solo para la ronda que el jugador tenía a la vista ----

    /** Todo lo que un lanzamiento rechazado no puede haber cambiado. */
    private static String estadoDe(Combate c) {
        return List.of(c.vidaEnemigo(), c.corazones(), c.cursor(), c.ronda(), c.ordenHechizos(),
                String.valueOf(c.camino()), c.estado()).toString();
    }

    @Test
    void la_ronda_empieza_en_la_que_recibe_y_avanza_con_cada_lanzamiento_sea_cual_sea_su_efectividad() {
        Enemigo boss = Fixtures.boss("b");
        // La partida ya jugó 12 rondas en otros combates: este sigue la cuenta y no vuelve a 0.
        Combate combate = Combate.iniciar(boss, 12, INVERSO);
        assertThat(combate.ronda()).isEqualTo(12);

        combate.lanzar(12, "c", boss, INVERSO); // ERROR: la situación se repite, pero la ronda avanza
        assertThat(combate.ronda()).isEqualTo(13);
        combate.lanzar(13, "b", boss, INVERSO); // PARCIAL
        assertThat(combate.ronda()).isEqualTo(14);
        combate.lanzar(14, "a", boss, INVERSO); // CRITICO
        assertThat(combate.ronda()).isEqualTo(15);
    }

    @Test
    void reenviar_un_critico_no_se_juega_contra_la_situacion_siguiente() {
        Enemigo boss = Fixtures.boss("b");
        Combate combate = Combate.iniciar(boss, 0, INVERSO);
        combate.lanzar(0, "a", boss, INVERSO);
        String antes = estadoDe(combate);

        // La situación nueva también tiene un hechizo "a", pero la ronda 0 ya se jugó.
        assertThatThrownBy(() -> combate.lanzar(0, "a", boss, INVERSO)).isInstanceOf(ReglaVioladaException.class);

        assertThat(estadoDe(combate)).isEqualTo(antes);
    }

    @Test
    void reenviar_un_error_no_cuesta_un_segundo_corazon() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);
        combate.lanzar(0, "c", menor, INVERSO);
        assertThat(combate.corazones()).isEqualTo(4);
        String antes = estadoDe(combate);

        assertThatThrownBy(() -> combate.lanzar(0, "c", menor, INVERSO)).isInstanceOf(ReglaVioladaException.class);

        assertThat(estadoDe(combate)).isEqualTo(antes);
    }

    @Test
    void una_ronda_que_todavia_no_llego_tambien_se_rechaza() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);
        String antes = estadoDe(combate);

        assertThatThrownBy(() -> combate.lanzar(1, "a", menor, INVERSO)).isInstanceOf(ReglaVioladaException.class);

        assertThat(estadoDe(combate)).isEqualTo(antes);
    }

    // ---- contenido que cambió con un combate guardado ----

    private static List<String> ids(List<Hechizo> hechizos) {
        return hechizos.stream().map(Hechizo::id).toList();
    }

    @Test
    void los_hechizos_salen_en_el_orden_guardado_mientras_sea_de_la_situacion_actual() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.rehidratar("m", 4, 5, 0, 0, List.of("b", "c", "a"), null, EstadoCombate.EN_CURSO);

        assertThat(ids(combate.hechizosEnOrden(menor))).containsExactly("b", "c", "a");
    }

    @Test
    void si_se_renombro_una_letra_el_orden_guardado_se_descarta_y_se_usa_el_de_la_situacion() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.rehidratar("m", 4, 5, 0, 0, List.of("b", "x", "a"), null, EstadoCombate.EN_CURSO);

        assertThat(ids(combate.hechizosEnOrden(menor))).containsExactly("a", "b", "c");
    }

    @Test
    void si_la_situacion_ahora_tiene_menos_hechizos_se_usa_el_orden_de_la_situacion() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.rehidratar("m", 4, 5, 0, 0, List.of("d", "b", "c", "a"), null,
                EstadoCombate.EN_CURSO);

        assertThat(ids(combate.hechizosEnOrden(menor))).containsExactly("a", "b", "c");
    }

    @Test
    void con_un_orden_vencido_se_sigue_jugando_y_un_error_lo_rebaraja_con_los_hechizos_de_ahora() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.rehidratar("m", 4, 5, 0, 0, List.of("b", "x", "a"), null, EstadoCombate.EN_CURSO);

        lanzar(combate, "c", menor, INVERSO);

        assertThat(combate.corazones()).isEqualTo(4);
        assertThat(combate.ordenHechizos()).containsExactly("c", "b", "a");
        assertThat(ids(combate.hechizosEnOrden(menor))).containsExactly("c", "b", "a");
    }

    @Test
    void rehidratar_conserva_situacion_y_orden() {
        Enemigo boss = Fixtures.boss("b");
        List<String> orden = new ArrayList<>(List.of("b", "c", "a"));

        Combate combate = Combate.rehidratar("b", 7, 3, 2, 9, orden, null, EstadoCombate.EN_CURSO);
        orden.clear();

        assertThat(combate.enemigoId()).isEqualTo("b");
        assertThat(combate.vidaEnemigo()).isEqualTo(7);
        assertThat(combate.corazones()).isEqualTo(3);
        assertThat(combate.cursor()).isEqualTo(2);
        assertThat(combate.ronda()).isEqualTo(9);
        assertThat(combate.ordenHechizos()).containsExactly("b", "c", "a");
        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(combate.situacionActual(boss).id()).isEqualTo("b-s3");
        combate.lanzar(9, "a", boss, INVERSO);
        assertThat(combate.ronda()).isEqualTo(10);
    }

    private static List<String> nombres(List<OpcionNoElegida> opciones) {
        return opciones.stream().map(OpcionNoElegida::nombre).toList();
    }

    @Test
    void tras_un_critico_trae_las_otras_opciones_ordenadas_por_efectividad() {
        Enemigo menor = Fixtures.menorConCuatroHechizos("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);

        ResultadoRonda r = lanzar(combate, "c", menor, INVERSO);

        assertThat(nombres(r.otrasOpciones()))
                .containsExactly("Hechizo parcial", "Hechizo erroneo 1", "Hechizo erroneo 2");
        assertThat(r.otrasOpciones()).extracting(OpcionNoElegida::efectividad)
                .containsExactly(Efectividad.PARCIAL, Efectividad.ERROR, Efectividad.ERROR);
        assertThat(r.otrasOpciones()).extracting(OpcionNoElegida::explicacion)
                .containsExactly("Explicacion parcial", "Explicacion erronea 1", "Explicacion erronea 2");
    }

    @Test
    void tras_un_parcial_la_primera_otra_opcion_es_el_critico() {
        Enemigo menor = Fixtures.menorConCuatroHechizos("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);

        ResultadoRonda r = lanzar(combate, "p", menor, INVERSO);

        assertThat(nombres(r.otrasOpciones()))
                .containsExactly("Hechizo critico", "Hechizo erroneo 1", "Hechizo erroneo 2");
        assertThat(r.otrasOpciones().get(0).efectividad()).isEqualTo(Efectividad.CRITICO);
    }

    @Test
    void tras_un_error_no_hay_otras_opciones() {
        Enemigo menor = Fixtures.menorConCuatroHechizos("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);

        ResultadoRonda r = lanzar(combate, "e1", menor, INVERSO);

        assertThat(r.efectividad()).isEqualTo(Efectividad.ERROR);
        assertThat(r.otrasOpciones()).isEmpty();
    }

    @Test
    void si_el_unico_parcial_es_el_elegido_no_queda_ninguno_en_la_lista() {
        Enemigo menor = Fixtures.menor("m");
        Combate combate = Combate.iniciar(menor, 0, INVERSO);

        ResultadoRonda r = lanzar(combate, "b", menor, INVERSO);

        assertThat(nombres(r.otrasOpciones())).containsExactly("Hechizo critico", "Hechizo erroneo");
        assertThat(r.otrasOpciones()).extracting(OpcionNoElegida::efectividad)
                .doesNotContain(Efectividad.PARCIAL);
    }

    @Test
    void la_opcion_elegida_nunca_esta_entre_las_otras() {
        for (String elegido : List.of("e1", "c", "p", "e2")) {
            Enemigo menor = Fixtures.menorConCuatroHechizos("m");
            Combate combate = Combate.iniciar(menor, 0, INVERSO);
            String nombreElegido = menor.situaciones().get(0).hechizo(elegido).nombre();

            ResultadoRonda r = lanzar(combate, elegido, menor, INVERSO);

            assertThat(nombres(r.otrasOpciones())).doesNotContain(nombreElegido);
        }
    }
}
