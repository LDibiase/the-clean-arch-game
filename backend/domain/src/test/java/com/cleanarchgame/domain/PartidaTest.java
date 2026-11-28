package com.cleanarchgame.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PartidaTest {

    private static final Barajador IDENTIDAD = ids -> ids;
    private static final int TOTAL = 6;

    private final UUID jugador = UUID.randomUUID();
    private final Calabozo uno = Fixtures.calabozo(1);
    private final Calabozo dos = Fixtures.calabozo(2);
    private final Calabozo seis = Fixtures.calabozoFinal(6);

    private Partida nueva() {
        return Partida.nueva(jugador, "Ada");
    }

    /** Partida guardada cuya cuenta de rondas va por la del combate (o en 0 sin combate), como la deja el juego. */
    private Partida enElCalabozo(int numero, Set<String> vencidos, Combate combate, Camino camino,
            boolean terminada) {
        return enElCalabozo(numero, vencidos, combate == null ? 0 : combate.ronda(), combate, camino, terminada);
    }

    private Partida enElCalabozo(int numero, Set<String> vencidos, int rondasJugadas, Combate combate,
            Camino camino, boolean terminada) {
        return Partida.rehidratar(jugador, "Ada", numero, vencidos, rondasJugadas, combate, camino, terminada);
    }

    /** Partida en el último calabozo con los dos menores ya vencidos. */
    private Partida frenteAlBossFinal() {
        return enElCalabozo(6, Set.of("m1", "m2"), null, null, false);
    }

    private void lanzar(Partida partida, Calabozo calabozo, String hechizo, int veces) {
        for (int i = 0; i < veces; i++) {
            lanzarHechizo(partida, hechizo, calabozo);
        }
    }

    /** Lanza en la ronda del combate (o en la de la partida si no hay combate), como el jugador que está al día. */
    private static ResultadoRonda lanzarHechizo(Partida partida, String hechizo, Calabozo calabozo) {
        int ronda = partida.combate().map(Combate::ronda).orElse(partida.rondasJugadas());
        return partida.lanzarHechizo(ronda, hechizo, calabozo, IDENTIDAD);
    }

    /** Vence al enemigo dado con críticos (2 de daño cada uno). */
    private void vencer(Partida partida, Calabozo calabozo, String enemigoId, int criticos) {
        partida.iniciarCombate(calabozo, enemigoId, IDENTIDAD);
        lanzar(partida, calabozo, "a", criticos);
    }

    private void vencerHastaElBoss(Partida partida, Calabozo calabozo) {
        vencer(partida, calabozo, "m1", 2);
        vencer(partida, calabozo, "m2", 2);
    }

    private void vencerAlBossFinal(Partida partida, Camino camino) {
        partida.iniciarCombate(seis, "boss-final", IDENTIDAD);
        lanzar(partida, seis, "a", 4);
        partida.elegirCamino(camino, seis, IDENTIDAD);
        lanzar(partida, seis, "a", 3);
    }

    /** Descripción completa del estado, para comprobar que una llamada rechazada no cambió nada. */
    private static String estadoDe(Partida p) {
        String combate = p.combate()
                .map(c -> List.of(c.enemigoId(), c.vidaEnemigo(), c.corazones(), c.cursor(), c.ronda(),
                        c.ordenHechizos(), String.valueOf(c.camino()), c.estado()).toString())
                .orElse("sin combate");
        return List.of(p.calabozoActual(), new java.util.TreeSet<>(p.enemigosVencidos()), p.rondasJugadas(), combate,
                p.caminoElegido().map(Enum::name).orElse("sin camino"), p.terminada()).toString();
    }

    // ---- creación ----

    @Test
    void nueva_empieza_en_el_primer_calabozo_sin_progreso() {
        Partida partida = nueva();

        assertThat(partida.jugadorId()).isEqualTo(jugador);
        assertThat(partida.calabozoActual()).isEqualTo(1);
        assertThat(partida.enemigosVencidos()).isEmpty();
        assertThat(partida.rondasJugadas()).isZero();
        assertThat(partida.combate()).isEmpty();
        assertThat(partida.caminoElegido()).isEmpty();
        assertThat(partida.terminada()).isFalse();
    }

    @Test
    void apodo_se_recorta_y_acepta_hasta_20_caracteres() {
        assertThat(Partida.nueva(jugador, "  Ada  ").apodo()).isEqualTo("Ada");
        assertThat(Partida.nueva(jugador, "  " + "x".repeat(20) + "  ").apodo()).hasSize(20);
        assertThat(Partida.nueva(jugador, "x").apodo()).isEqualTo("x");
    }

    @Test
    void apodo_invalido() {
        assertThatThrownBy(() -> Partida.nueva(jugador, "")).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> Partida.nueva(jugador, "   ")).isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> Partida.nueva(jugador, "x".repeat(21)))
                .isInstanceOf(DatoInvalidoException.class);
        assertThatThrownBy(() -> Partida.nueva(jugador, null)).isInstanceOf(IllegalArgumentException.class);
    }

    // ---- iniciar combate ----

    @Test
    void solo_se_puede_pelear_con_el_siguiente_enemigo_en_orden() {
        Partida partida = nueva();
        String antes = estadoDe(partida);

        assertThatThrownBy(() -> partida.iniciarCombate(uno, "m2", IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThatThrownBy(() -> partida.iniciarCombate(uno, "boss", IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);

        vencer(partida, uno, "m1", 2);
        String conM1Vencido = estadoDe(partida);

        assertThatThrownBy(() -> partida.iniciarCombate(uno, "m1", IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThatThrownBy(() -> partida.iniciarCombate(uno, "boss", IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(conM1Vencido);

        partida.iniciarCombate(uno, "m2", IDENTIDAD);
        assertThat(partida.combate().orElseThrow().enemigoId()).isEqualTo("m2");
    }

    @Test
    void enemigo_desconocido_se_rechaza() {
        Partida partida = nueva();
        String antes = estadoDe(partida);

        assertThatThrownBy(() -> partida.iniciarCombate(uno, "fantasma", IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void no_se_puede_iniciar_combate_con_otro_en_curso() {
        Partida partida = nueva();
        partida.iniciarCombate(uno, "m1", IDENTIDAD);
        lanzarHechizo(partida, "b", uno);
        String antes = estadoDe(partida);

        // m1 es el siguiente en orden: solo la regla del combate abierto lo rechaza.
        assertThatThrownBy(() -> partida.iniciarCombate(uno, "m1", IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void no_se_puede_iniciar_combate_mientras_se_espera_el_camino() {
        Partida partida = frenteAlBossFinal();
        partida.iniciarCombate(seis, "boss-final", IDENTIDAD);
        lanzar(partida, seis, "a", 4);
        assertThat(partida.combate().orElseThrow().estado()).isEqualTo(EstadoCombate.ESPERANDO_CAMINO);
        String antes = estadoDe(partida);

        assertThatThrownBy(() -> partida.iniciarCombate(seis, "boss-final", IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void tras_perder_se_puede_reintentar_el_mismo_enemigo() {
        Partida partida = nueva();
        partida.iniciarCombate(uno, "m1", IDENTIDAD);
        lanzarHechizo(partida, "a", uno);
        lanzar(partida, uno, "c", Combate.CORAZONES_INICIALES);
        assertThat(partida.combate().orElseThrow().estado()).isEqualTo(EstadoCombate.PERDIDO);
        assertThat(partida.enemigosVencidos()).isEmpty();

        partida.iniciarCombate(uno, "m1", IDENTIDAD);

        Combate reintento = partida.combate().orElseThrow();
        assertThat(reintento.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(reintento.corazones()).isEqualTo(Combate.CORAZONES_INICIALES);
        assertThat(reintento.vidaEnemigo()).isEqualTo(TipoEnemigo.MENOR.vida());
    }

    // ---- lanzar hechizo ----

    @Test
    void lanzar_sin_combate() {
        Partida partida = nueva();
        String antes = estadoDe(partida);

        assertThatThrownBy(() -> lanzarHechizo(partida, "a", uno))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void lanzar_con_el_combate_terminado_se_rechaza() {
        Partida partida = nueva();
        partida.iniciarCombate(uno, "m1", IDENTIDAD);
        lanzar(partida, uno, "c", Combate.CORAZONES_INICIALES);
        String antes = estadoDe(partida);

        assertThatThrownBy(() -> lanzarHechizo(partida, "a", uno))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void lanzar_devuelve_el_resultado_del_combate() {
        Partida partida = nueva();
        partida.iniciarCombate(uno, "m1", IDENTIDAD);

        ResultadoRonda resultado = lanzarHechizo(partida, "b", uno);

        assertThat(resultado.efectividad()).isEqualTo(Efectividad.PARCIAL);
        assertThat(resultado.danio()).isEqualTo(1);
        assertThat(partida.combate().orElseThrow().vidaEnemigo()).isEqualTo(3);
    }

    @Test
    void lanzar_con_una_ronda_ya_jugada_se_rechaza_y_no_cambia_nada() {
        Partida partida = nueva();
        partida.iniciarCombate(uno, "m1", IDENTIDAD);
        partida.lanzarHechizo(0, "a", uno, IDENTIDAD);
        String antes = estadoDe(partida);

        // Un segundo crítico vencería a m1: el pedido repetido no puede contar.
        assertThatThrownBy(() -> partida.lanzarHechizo(0, "a", uno, IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void ganar_marca_al_enemigo_como_vencido() {
        Partida partida = nueva();
        partida.iniciarCombate(uno, "m1", IDENTIDAD);
        lanzarHechizo(partida, "a", uno);
        assertThat(partida.enemigosVencidos()).isEmpty();

        lanzarHechizo(partida, "a", uno);

        assertThat(partida.enemigosVencidos()).containsExactly("m1");
        assertThat(partida.combate().orElseThrow().estado()).isEqualTo(EstadoCombate.GANADO);
        assertThat(partida.terminada()).isFalse();
        assertThat(partida.caminoElegido()).isEmpty();
    }

    @Test
    void perder_o_golpear_sin_ganar_no_marca_al_enemigo_como_vencido() {
        Partida partida = nueva();
        partida.iniciarCombate(uno, "m1", IDENTIDAD);
        lanzarHechizo(partida, "b", uno);
        assertThat(partida.enemigosVencidos()).isEmpty();

        lanzar(partida, uno, "c", Combate.CORAZONES_INICIALES);

        assertThat(partida.combate().orElseThrow().estado()).isEqualTo(EstadoCombate.PERDIDO);
        assertThat(partida.enemigosVencidos()).isEmpty();
    }

    @Test
    void vencer_a_un_boss_comun_no_termina_la_partida() {
        Partida partida = nueva();
        vencerHastaElBoss(partida, uno);

        vencer(partida, uno, "boss", 5);

        assertThat(partida.enemigosVencidos()).containsExactlyInAnyOrder("m1", "m2", "boss");
        assertThat(partida.terminada()).isFalse();
        assertThat(partida.caminoElegido()).isEmpty();
    }

    // ---- elegir camino ----

    @Test
    void elegir_camino_sin_combate() {
        Partida partida = frenteAlBossFinal();
        String antes = estadoDe(partida);

        assertThatThrownBy(() -> partida.elegirCamino(Camino.ESTRANGULAR, seis, IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void elegir_camino_fuera_de_la_espera_se_rechaza() {
        Partida partida = frenteAlBossFinal();
        partida.iniciarCombate(seis, "boss-final", IDENTIDAD);
        String antes = estadoDe(partida);

        assertThatThrownBy(() -> partida.elegirCamino(Camino.ESTRANGULAR, seis, IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void elegir_camino_reanuda_el_combate_y_aun_no_registra_el_camino() {
        Partida partida = frenteAlBossFinal();
        partida.iniciarCombate(seis, "boss-final", IDENTIDAD);
        lanzar(partida, seis, "a", 4);

        partida.elegirCamino(Camino.REFACTOR_INTERNO, seis, IDENTIDAD);

        Combate combate = partida.combate().orElseThrow();
        assertThat(combate.estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(combate.camino()).isEqualTo(Camino.REFACTOR_INTERNO);
        assertThat(partida.caminoElegido()).isEmpty();
        assertThat(partida.terminada()).isFalse();
    }

    // ---- bajar ----

    @Test
    void no_se_puede_bajar_sin_vencer_al_boss() {
        Partida partida = nueva();
        vencerHastaElBoss(partida, uno);
        String antes = estadoDe(partida);

        assertThat(partida.puedeBajar(uno, TOTAL)).isFalse();
        assertThatThrownBy(() -> partida.bajar(uno, TOTAL)).isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void no_se_puede_bajar_con_un_combate_abierto() {
        Combate enCurso = Combate.iniciar(uno.boss(), 0, IDENTIDAD);
        Partida partida = enElCalabozo(1, Set.of("m1", "m2", "boss"), enCurso, null, false);
        String antes = estadoDe(partida);

        assertThat(partida.puedeBajar(uno, TOTAL)).isFalse();
        assertThatThrownBy(() -> partida.bajar(uno, TOTAL)).isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void no_se_puede_bajar_desde_el_ultimo_calabozo() {
        Partida partida = frenteAlBossFinal();
        vencerAlBossFinal(partida, Camino.ESTRANGULAR);
        String antes = estadoDe(partida);

        assertThat(partida.puedeBajar(seis, TOTAL)).isFalse();
        assertThatThrownBy(() -> partida.bajar(seis, TOTAL)).isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void bajar_pasa_al_siguiente_calabozo_y_limpia_el_combate() {
        Partida partida = nueva();
        vencerHastaElBoss(partida, uno);
        vencer(partida, uno, "boss", 5);
        assertThat(partida.puedeBajar(uno, TOTAL)).isTrue();

        partida.bajar(uno, TOTAL);

        assertThat(partida.calabozoActual()).isEqualTo(2);
        assertThat(partida.enemigosVencidos()).isEmpty();
        assertThat(partida.combate()).isEmpty();
        // Los ids se repiten entre calabozos: con m1 de nuevo disponible, el progreso se reinició.
        partida.iniciarCombate(dos, "m1", IDENTIDAD);
        assertThat(partida.combate().orElseThrow().enemigoId()).isEqualTo("m1");
    }

    // ---- boss final ----

    @Test
    void vencer_al_boss_final_termina_la_partida_y_registra_el_camino() {
        Partida partida = frenteAlBossFinal();

        vencerAlBossFinal(partida, Camino.ESTRANGULAR);

        assertThat(partida.terminada()).isTrue();
        assertThat(partida.caminoElegido()).contains(Camino.ESTRANGULAR);
        assertThat(partida.enemigosVencidos()).contains("boss-final");
        assertThat(partida.combate().orElseThrow().estado()).isEqualTo(EstadoCombate.GANADO);
    }

    @Test
    void partida_terminada_permite_repetir_al_boss_final() {
        Partida partida = frenteAlBossFinal();
        vencerAlBossFinal(partida, Camino.ESTRANGULAR);

        partida.iniciarCombate(seis, "boss-final", IDENTIDAD);

        assertThat(partida.combate().orElseThrow().estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(partida.combate().orElseThrow().vidaEnemigo()).isEqualTo(TipoEnemigo.BOSS_FINAL.vida());
        lanzar(partida, seis, "a", 4);
        partida.elegirCamino(Camino.REFACTOR_INTERNO, seis, IDENTIDAD);
        lanzar(partida, seis, "a", 3);

        assertThat(partida.terminada()).isTrue();
        assertThat(partida.caminoElegido()).contains(Camino.REFACTOR_INTERNO);
    }

    @Test
    void sin_terminar_no_se_repite_al_boss_final_aunque_figure_vencido() {
        Partida partida = enElCalabozo(6, Set.of("m1", "m2", "boss-final"), null, null, false);
        String antes = estadoDe(partida);

        assertThatThrownBy(() -> partida.iniciarCombate(seis, "boss-final", IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void terminada_solo_se_repite_el_boss_final_y_no_otros_enemigos() {
        Partida partida = enElCalabozo(6, Set.of("m1", "m2", "boss-final"), null, Camino.ESTRANGULAR, true);
        String antes = estadoDe(partida);

        assertThatThrownBy(() -> partida.iniciarCombate(seis, "m1", IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void terminada_no_permite_repetir_a_un_boss_que_no_es_el_final() {
        Partida partida = enElCalabozo(6, Set.of("m1", "m2", "boss"), null, Camino.ESTRANGULAR, true);
        String antes = estadoDe(partida);

        assertThatThrownBy(() -> partida.iniciarCombate(Fixtures.calabozo(6), "boss", IDENTIDAD))
                .isInstanceOf(ReglaVioladaException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    // ---- rondas: la cuenta es de toda la partida, así que una ronda vale en un solo combate ----

    private static int rondaDelCombate(Partida partida) {
        return partida.combate().orElseThrow().ronda();
    }

    /**
     * Ninguna ronda entre {@code desde} y {@code hasta} (sin incluirla) vale ahora: cada lanzamiento se rechaza y la
     * partida queda como estaba. Se lanza el hechizo erróneo, el que le costaría un corazón al jugador si se jugara.
     */
    private static void rechazaLasRondas(Partida partida, Calabozo calabozo, int desde, int hasta) {
        String antes = estadoDe(partida);
        for (int ronda = desde; ronda < hasta; ronda++) {
            int vieja = ronda;
            assertThatThrownBy(() -> partida.lanzarHechizo(vieja, "c", calabozo, IDENTIDAD))
                    .as("ronda %d", vieja)
                    .isInstanceOf(ReglaVioladaException.class);
        }
        assertThat(estadoDe(partida)).isEqualTo(antes);
    }

    @Test
    void contra_el_siguiente_enemigo_una_ronda_del_combate_anterior_se_rechaza() {
        Partida partida = nueva();
        partida.iniciarCombate(uno, "m1", IDENTIDAD);
        lanzarHechizo(partida, "c", uno);
        lanzar(partida, uno, "a", 2);
        assertThat(partida.rondasJugadas()).isEqualTo(3);

        partida.iniciarCombate(uno, "m2", IDENTIDAD);

        // Una pestaña vieja que sigue mostrando a m1 manda una de sus rondas, con una letra que m2 también tiene.
        assertThat(rondaDelCombate(partida)).isEqualTo(3);
        assertThat(partida.rondasJugadas()).isEqualTo(3);
        rechazaLasRondas(partida, uno, 0, 3);
    }

    @Test
    void al_reintentar_tras_perder_una_ronda_del_combate_perdido_se_rechaza() {
        Partida partida = nueva();
        partida.iniciarCombate(uno, "m1", IDENTIDAD);
        lanzar(partida, uno, "c", Combate.CORAZONES_INICIALES);
        assertThat(partida.combate().orElseThrow().estado()).isEqualTo(EstadoCombate.PERDIDO);

        partida.iniciarCombate(uno, "m1", IDENTIDAD);

        assertThat(rondaDelCombate(partida)).isEqualTo(Combate.CORAZONES_INICIALES);
        assertThat(partida.rondasJugadas()).isEqualTo(Combate.CORAZONES_INICIALES);
        rechazaLasRondas(partida, uno, 0, Combate.CORAZONES_INICIALES);
    }

    @Test
    void al_repetir_al_boss_final_una_ronda_de_la_pelea_anterior_se_rechaza() {
        Partida partida = frenteAlBossFinal();
        vencerAlBossFinal(partida, Camino.ESTRANGULAR); // 4 lanzamientos en la fase común y 3 en la de camino

        partida.iniciarCombate(seis, "boss-final", IDENTIDAD);

        assertThat(rondaDelCombate(partida)).isEqualTo(7);
        assertThat(partida.rondasJugadas()).isEqualTo(7);
        rechazaLasRondas(partida, seis, 0, 7);
    }

    @Test
    void tras_bajar_una_ronda_del_calabozo_anterior_se_rechaza_en_el_primer_combate() {
        Partida partida = nueva();
        vencerHastaElBoss(partida, uno);
        vencer(partida, uno, "boss", 5); // 2 + 2 + 5 lanzamientos

        partida.bajar(uno, TOTAL);

        // Bajar descarta el combate, pero no la cuenta.
        assertThat(partida.combate()).isEmpty();
        assertThat(partida.rondasJugadas()).isEqualTo(9);
        partida.iniciarCombate(dos, "m1", IDENTIDAD);
        assertThat(rondaDelCombate(partida)).isEqualTo(9);
        rechazaLasRondas(partida, dos, 0, 9);
    }

    @Test
    void elegir_el_camino_no_reinicia_la_ronda_y_las_de_la_fase_comun_se_rechazan() {
        // La partida ya lleva 20 rondas en los calabozos anteriores.
        Partida partida = enElCalabozo(6, Set.of("m1", "m2"), 20, null, null, false);
        partida.iniciarCombate(seis, "boss-final", IDENTIDAD);
        lanzar(partida, seis, "a", 4);

        partida.elegirCamino(Camino.REFACTOR_INTERNO, seis, IDENTIDAD);

        assertThat(rondaDelCombate(partida)).isEqualTo(24);
        assertThat(partida.rondasJugadas()).isEqualTo(24);
        rechazaLasRondas(partida, seis, 0, 24);
        partida.lanzarHechizo(24, "a", seis, IDENTIDAD);
        assertThat(partida.rondasJugadas()).isEqualTo(25);
    }

    @Test
    void un_combate_huerfano_no_hace_retroceder_la_cuenta() {
        // Una edición del contenido renombró al enemigo de un combate que iba por la ronda 6, y la cuenta guardada
        // quedó atrás (una versión anterior siguió jugando ese combate sin conocerla).
        Combate huerfano = Combate.rehidratar("m1-viejo", 3, 4, 1, 6, List.of("a", "b", "c"), null,
                EstadoCombate.EN_CURSO);
        Partida partida = enElCalabozo(1, Set.of(), 2, huerfano, null, false);
        assertThat(partida.combateEn(uno)).isEmpty();

        partida.iniciarCombate(uno, "m1", IDENTIDAD);

        assertThat(rondaDelCombate(partida)).isEqualTo(6);
        assertThat(partida.rondasJugadas()).isEqualTo(6);
        rechazaLasRondas(partida, uno, 0, 6);
    }

    /** Lanzamientos aceptados en lo que va del test, contados aparte de la partida. */
    private int lanzados;

    /** Inicia el combate y lanza {@code veces} veces, comprobando antes de cada lanzamiento que va por la que sigue. */
    private void pelear(Partida partida, Calabozo calabozo, String enemigoId, String hechizo, int veces) {
        partida.iniciarCombate(calabozo, enemigoId, IDENTIDAD);
        lanzarContando(partida, calabozo, hechizo, veces);
    }

    private void lanzarContando(Partida partida, Calabozo calabozo, String hechizo, int veces) {
        for (int i = 0; i < veces; i++) {
            assertThat(rondaDelCombate(partida)).isEqualTo(lanzados);
            lanzarHechizo(partida, hechizo, calabozo);
            lanzados++;
        }
    }

    @Test
    void en_toda_la_partida_cada_lanzamiento_va_en_la_ronda_siguiente_y_ninguna_se_repite() {
        int total = 3;
        Calabozo tres = Fixtures.calabozoFinal(3);
        Partida partida = nueva();

        // Calabozo 1: pierde contra m1, lo reintenta y vence a todos.
        pelear(partida, uno, "m1", "c", Combate.CORAZONES_INICIALES);
        pelear(partida, uno, "m1", "a", 2);
        pelear(partida, uno, "m2", "a", 2);
        pelear(partida, uno, "boss", "a", 5);
        partida.bajar(uno, total);
        assertThat(partida.rondasJugadas()).isEqualTo(lanzados);

        pelear(partida, dos, "m1", "a", 2);
        pelear(partida, dos, "m2", "a", 2);
        pelear(partida, dos, "boss", "a", 5);
        partida.bajar(dos, total);
        assertThat(partida.rondasJugadas()).isEqualTo(lanzados);

        // Calabozo final: el boss final por un camino, una revancha perdida en la fase de camino y otra ganada.
        pelear(partida, tres, "m1", "a", 2);
        pelear(partida, tres, "m2", "a", 2);
        pelear(partida, tres, "boss-final", "a", 4);
        partida.elegirCamino(Camino.ESTRANGULAR, tres, IDENTIDAD);
        lanzarContando(partida, tres, "a", 3);
        assertThat(partida.terminada()).isTrue();
        pelear(partida, tres, "boss-final", "a", 4);
        partida.elegirCamino(Camino.REFACTOR_INTERNO, tres, IDENTIDAD);
        lanzarContando(partida, tres, "c", Combate.CORAZONES_INICIALES);
        assertThat(partida.combate().orElseThrow().estado()).isEqualTo(EstadoCombate.PERDIDO);
        pelear(partida, tres, "boss-final", "a", 4);
        partida.elegirCamino(Camino.REFACTOR_INTERNO, tres, IDENTIDAD);
        lanzarContando(partida, tres, "a", 3);

        assertThat(partida.caminoElegido()).contains(Camino.REFACTOR_INTERNO);
        assertThat(partida.rondasJugadas()).isEqualTo(lanzados);
    }

    // ---- calabozo incorrecto ----

    @Test
    void un_calabozo_que_no_es_el_actual_es_un_error_de_programacion() {
        Partida partida = nueva();
        partida.iniciarCombate(uno, "m1", IDENTIDAD);
        String antes = estadoDe(partida);

        assertThatThrownBy(() -> lanzarHechizo(partida, "a", dos))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> partida.elegirCamino(Camino.ESTRANGULAR, dos, IDENTIDAD))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> partida.puedeBajar(dos, TOTAL)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> partida.bajar(dos, TOTAL)).isInstanceOf(IllegalArgumentException.class);
        assertThat(estadoDe(partida)).isEqualTo(antes);

        Partida sinCombate = nueva();
        assertThatThrownBy(() -> sinCombate.iniciarCombate(dos, "m1", IDENTIDAD))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(sinCombate.combate()).isEmpty();
    }

    @Test
    void puede_bajar_rechaza_el_calabozo_equivocado_aunque_su_boss_figure_vencido() {
        Partida partida = enElCalabozo(1, Set.of("m1", "m2", "boss"), null, null, false);

        assertThatThrownBy(() -> partida.puedeBajar(dos, TOTAL)).isInstanceOf(IllegalArgumentException.class);
    }

    // ---- puedeEnfrentar ----

    @Test
    void puede_enfrentar_solo_al_siguiente_en_orden() {
        Partida partida = nueva();

        assertThat(partida.puedeEnfrentar(uno, uno.enemigo("m1"))).isTrue();
        assertThat(partida.puedeEnfrentar(uno, uno.enemigo("m2"))).isFalse();
        assertThat(partida.puedeEnfrentar(uno, uno.enemigo("boss"))).isFalse();
    }

    @Test
    void puede_enfrentar_es_falso_para_todos_con_un_combate_abierto() {
        Partida partida = nueva();
        partida.iniciarCombate(uno, "m1", IDENTIDAD);

        assertThat(uno.enemigos()).noneMatch(e -> partida.puedeEnfrentar(uno, e));
    }

    @Test
    void puede_enfrentar_al_boss_final_de_una_partida_terminada() {
        Partida partida = enElCalabozo(6, Set.of("m1", "m2", "boss-final"), null, Camino.ESTRANGULAR, true);

        assertThat(partida.puedeEnfrentar(seis, seis.enemigo("boss-final"))).isTrue();
        assertThat(partida.puedeEnfrentar(seis, seis.enemigo("m1"))).isFalse();
    }

    @Test
    void puede_enfrentar_no_al_boss_final_de_una_partida_sin_terminar() {
        Partida partida = enElCalabozo(6, Set.of("m1", "m2", "boss-final"), null, null, false);

        assertThat(partida.puedeEnfrentar(seis, seis.enemigo("boss-final"))).isFalse();
    }

    @Test
    void puede_enfrentar_rechaza_el_calabozo_equivocado() {
        Partida partida = nueva();

        assertThatThrownBy(() -> partida.puedeEnfrentar(dos, dos.enemigo("m1")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---- contenido que cambió con un combate guardado ----

    @Test
    void un_combate_contra_un_enemigo_que_ya_no_esta_en_el_calabozo_cuenta_como_ausente() {
        // Una edición del contenido renombró al enemigo con el que la partida estaba peleando.
        Combate huerfano = Combate.rehidratar("m1-viejo", 3, 4, 1, 2, List.of("a", "b", "c"), null,
                EstadoCombate.EN_CURSO);
        Partida partida = enElCalabozo(1, Set.of(), huerfano, null, false);

        assertThat(partida.combateEn(uno)).isEmpty();
        assertThat(partida.puedeEnfrentar(uno, uno.enemigo("m1"))).isTrue();
        assertThatThrownBy(() -> lanzarHechizo(partida, "a", uno)).isInstanceOf(ReglaVioladaException.class);

        partida.iniciarCombate(uno, "m1", IDENTIDAD);

        assertThat(partida.combateEn(uno).orElseThrow().enemigoId()).isEqualTo("m1");
        assertThat(partida.combate().orElseThrow().enemigoId()).isEqualTo("m1");
    }

    @Test
    void un_combate_huerfano_no_impide_bajar_con_el_boss_vencido() {
        Combate huerfano = Combate.rehidratar("jefe-viejo", 5, 4, 2, 3, List.of("a", "b", "c"), null,
                EstadoCombate.EN_CURSO);
        Partida partida = enElCalabozo(1, Set.of("m1", "m2", "boss"), huerfano, null, false);

        assertThat(partida.puedeBajar(uno, TOTAL)).isTrue();
    }

    @Test
    void combate_en_tambien_exige_el_calabozo_actual() {
        Partida partida = nueva();

        assertThatThrownBy(() -> partida.combateEn(dos)).isInstanceOf(IllegalArgumentException.class);
    }

    // ---- rehidratar ----

    @Test
    void rehidratar_copia_el_conjunto_y_no_expone_el_interno() {
        Set<String> origen = new HashSet<>(Set.of("m1"));
        Partida partida = enElCalabozo(1, origen, null, null, false);

        origen.add("m2");

        assertThat(partida.enemigosVencidos()).containsExactly("m1");
        Set<String> vista = partida.enemigosVencidos();
        assertThatThrownBy(() -> vista.add("x")).isInstanceOf(UnsupportedOperationException.class);
        assertThat(partida.enemigosVencidos()).containsExactly("m1");
    }

    @Test
    void rehidratar_conserva_los_valores_guardados_sin_revalidarlos() {
        Combate combate = Combate.rehidratar("boss-final", 0, 3, 1, 8, List.of("a"), Camino.ESTRANGULAR,
                EstadoCombate.GANADO);

        Partida partida = enElCalabozo(6, Set.of("m1", "m2", "boss-final"), 11, combate, Camino.ESTRANGULAR, true);

        assertThat(partida.calabozoActual()).isEqualTo(6);
        assertThat(partida.rondasJugadas()).isEqualTo(11);
        assertThat(partida.combate()).containsSame(combate);
        assertThat(partida.apodo()).isEqualTo("Ada");
        assertThat(partida.jugadorId()).isEqualTo(jugador);
        assertThat(partida.enemigosVencidos()).containsExactlyInAnyOrder("m1", "m2", "boss-final");
        assertThat(partida.caminoElegido()).contains(Camino.ESTRANGULAR);
        assertThat(partida.terminada()).isTrue();
    }

    @Test
    void rehidratar_no_deja_la_cuenta_por_detras_del_combate_guardado() {
        // Una versión anterior pudo seguir jugando el combate sin conocer la cuenta: la cuenta se pone a la par.
        Combate ganado = Combate.rehidratar("m1", 0, 5, 1, 6, List.of("a", "b", "c"), null, EstadoCombate.GANADO);

        Partida atrasada = enElCalabozo(1, Set.of("m1"), 2, ganado, null, false);
        Partida adelantada = enElCalabozo(1, Set.of("m1"), 9, ganado, null, false);

        assertThat(atrasada.rondasJugadas()).isEqualTo(6);
        assertThat(adelantada.rondasJugadas()).isEqualTo(9);
        atrasada.iniciarCombate(uno, "m2", IDENTIDAD);
        assertThat(rondaDelCombate(atrasada)).isEqualTo(6);
    }

    @Test
    void una_partida_terminada_rehidratada_permite_repetir_al_boss_final() {
        Combate ganado = Combate.rehidratar("boss-final", 0, 3, 1, 8, List.of("a"), Camino.ESTRANGULAR,
                EstadoCombate.GANADO);
        Partida partida = enElCalabozo(6, Set.of("m1", "m2", "boss-final"), ganado, Camino.ESTRANGULAR, true);

        partida.iniciarCombate(seis, "boss-final", IDENTIDAD);

        assertThat(partida.combate().orElseThrow().estado()).isEqualTo(EstadoCombate.EN_CURSO);
        assertThat(partida.combate().orElseThrow()).isNotSameAs(ganado);
    }
}
