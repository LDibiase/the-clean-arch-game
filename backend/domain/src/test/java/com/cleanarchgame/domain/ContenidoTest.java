package com.cleanarchgame.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ContenidoTest {

    private static Hechizo h(String id, Efectividad e) {
        return new Hechizo(id, "n" + id, e, "x");
    }

    private static Situacion situacionCon(List<Hechizo> hechizos) {
        return new Situacion("s", "ctx", "cod", "fix", null, hechizos);
    }

    private static List<Situacion> situaciones(String prefijo, int n) {
        List<Situacion> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            l.add(Fixtures.situacion(prefijo + i));
        }
        return l;
    }

    private static Enemigo enemigo(TipoEnemigo tipo, List<Situacion> situaciones) {
        return new Enemigo("e", "E", tipo, "c", situaciones);
    }

    @Test
    void danio_por_efectividad() {
        assertThat(Efectividad.CRITICO.danio()).isEqualTo(2);
        assertThat(Efectividad.PARCIAL.danio()).isEqualTo(1);
        assertThat(Efectividad.ERROR.danio()).isEqualTo(0);
    }

    @Test
    void vida_por_tipo_de_enemigo() {
        assertThat(TipoEnemigo.MENOR.vida()).isEqualTo(4);
        assertThat(TipoEnemigo.BOSS.vida()).isEqualTo(10);
        assertThat(TipoEnemigo.BOSS_FINAL.vida()).isEqualTo(14);
        assertThat(TipoEnemigo.BOSS_FINAL.vidaFaseComun()).isEqualTo(8);
        assertThat(TipoEnemigo.MENOR.vidaFaseComun()).isEqualTo(4);
        assertThat(TipoEnemigo.BOSS.vidaFaseComun()).isEqualTo(10);
    }

    @Test
    void situacion_valida_se_construye_y_busca_hechizos() {
        Situacion s = Fixtures.situacion("s1");
        assertThat(s.hechizo("b").efectividad()).isEqualTo(Efectividad.PARCIAL);
        assertThatThrownBy(() -> s.hechizo("zzz")).isInstanceOf(ReglaVioladaException.class);
    }

    @Test
    void situacion_requiere_entre_3_y_4_hechizos() {
        assertThatThrownBy(() -> situacionCon(
                List.of(h("a", Efectividad.CRITICO), h("c", Efectividad.ERROR))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> situacionCon(List.of(
                h("a", Efectividad.CRITICO), h("b", Efectividad.PARCIAL), h("c", Efectividad.ERROR),
                h("d", Efectividad.ERROR), h("e", Efectividad.ERROR))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(situacionCon(List.of(
                h("a", Efectividad.CRITICO), h("b", Efectividad.PARCIAL), h("c", Efectividad.ERROR),
                h("d", Efectividad.ERROR))).hechizos()).hasSize(4);
    }

    @Test
    void situacion_requiere_al_menos_un_critico() {
        assertThatThrownBy(() -> situacionCon(List.of(
                h("a", Efectividad.PARCIAL), h("b", Efectividad.PARCIAL), h("c", Efectividad.ERROR))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void situacion_requiere_al_menos_un_error() {
        assertThatThrownBy(() -> situacionCon(List.of(
                h("a", Efectividad.CRITICO), h("b", Efectividad.PARCIAL), h("c", Efectividad.PARCIAL))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ids_de_hechizo_no_se_repiten() {
        assertThatThrownBy(() -> situacionCon(List.of(
                h("a", Efectividad.CRITICO), h("a", Efectividad.PARCIAL), h("c", Efectividad.ERROR))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ids_y_nombres_no_pueden_ser_nulos_ni_vacios() {
        assertThatThrownBy(() -> new Hechizo(null, "n", Efectividad.ERROR, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Hechizo("a", " ", Efectividad.ERROR, "x"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Situacion(" ", "c", "c", "f", null, Fixtures.hechizos()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Enemigo("e", null, TipoEnemigo.MENOR, "c", situaciones("x", 3)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void enemigo_menor_requiere_al_menos_3_situaciones() {
        assertThatThrownBy(() -> enemigo(TipoEnemigo.MENOR, situaciones("x", 2)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(enemigo(TipoEnemigo.MENOR, situaciones("x", 3)).situaciones()).hasSize(3);
    }

    @Test
    void boss_requiere_al_menos_6() {
        assertThatThrownBy(() -> enemigo(TipoEnemigo.BOSS, situaciones("x", 5)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(enemigo(TipoEnemigo.BOSS, situaciones("x", 6)).situaciones()).hasSize(6);
    }

    @Test
    void boss_final_requiere_4_comunes_y_3_por_cada_camino() {
        List<Situacion> pocasComunes = new ArrayList<>(situaciones("c", 3));
        for (Camino c : Camino.values()) {
            for (int i = 0; i < 3; i++) {
                pocasComunes.add(Fixtures.situacionDeCamino(c + "" + i, c));
            }
        }
        assertThatThrownBy(() -> enemigo(TipoEnemigo.BOSS_FINAL, pocasComunes))
                .isInstanceOf(IllegalArgumentException.class);

        List<Situacion> pocasDeUnCamino = new ArrayList<>(situaciones("c", 4));
        for (int i = 0; i < 3; i++) {
            pocasDeUnCamino.add(Fixtures.situacionDeCamino("e" + i, Camino.ESTRANGULAR));
        }
        for (int i = 0; i < 2; i++) {
            pocasDeUnCamino.add(Fixtures.situacionDeCamino("r" + i, Camino.REFACTOR_INTERNO));
        }
        assertThatThrownBy(() -> enemigo(TipoEnemigo.BOSS_FINAL, pocasDeUnCamino))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void situaciones_de_camino_se_filtran() {
        Enemigo fin = Fixtures.bossFinal("fin");
        assertThat(fin.situacionesDe(null)).hasSize(4).allMatch(s -> s.camino() == null);
        assertThat(fin.situacionesDe(Camino.ESTRANGULAR)).hasSize(3)
                .allMatch(s -> s.camino() == Camino.ESTRANGULAR);
        assertThat(fin.situacionesDe(Camino.REFACTOR_INTERNO)).hasSize(3);
        assertThat(Fixtures.menor("m").situacionesDe(null)).hasSize(3);
    }

    @Test
    void solo_el_boss_final_admite_situaciones_con_camino() {
        List<Situacion> conCamino = new ArrayList<>(situaciones("x", 6));
        conCamino.add(Fixtures.situacionDeCamino("y", Camino.ESTRANGULAR));
        assertThatThrownBy(() -> enemigo(TipoEnemigo.BOSS, conCamino))
                .isInstanceOf(IllegalArgumentException.class);
        List<Situacion> menorConCamino = new ArrayList<>(situaciones("x", 3));
        menorConCamino.add(Fixtures.situacionDeCamino("y", Camino.REFACTOR_INTERNO));
        assertThatThrownBy(() -> enemigo(TipoEnemigo.MENOR, menorConCamino))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void calabozo_requiere_que_solo_el_ultimo_enemigo_sea_boss() {
        assertThatThrownBy(() -> new Calabozo(1, "n", "i", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Calabozo(1, "n", "i",
                List.of(Fixtures.menor("m1"), Fixtures.menor("m2"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Calabozo(1, "n", "i",
                List.of(Fixtures.boss("b"), Fixtures.menor("m1"), Fixtures.boss("b2"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Calabozo(1, "n", "i",
                List.of(Fixtures.menor("m1"), Fixtures.menor("m1"), Fixtures.boss("b"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(Fixtures.calabozo(1).boss().tipo()).isEqualTo(TipoEnemigo.BOSS);
        assertThat(Fixtures.calabozoFinal(6).boss().tipo()).isEqualTo(TipoEnemigo.BOSS_FINAL);
    }

    @Test
    void calabozo_busca_enemigo_por_id() {
        Calabozo c = Fixtures.calabozo(1);
        assertThat(c.enemigo("m2").id()).isEqualTo("m2");
        assertThatThrownBy(() -> c.enemigo("zzz")).isInstanceOf(ReglaVioladaException.class);
    }

    @Test
    void siguiente_enemigo_respeta_el_orden() {
        Calabozo c = Fixtures.calabozo(1);
        assertThat(c.siguienteA(Set.of()).map(Enemigo::id)).contains("m1");
        assertThat(c.siguienteA(Set.of("m1")).map(Enemigo::id)).contains("m2");
        assertThat(c.siguienteA(Set.of("m1", "m2")).map(Enemigo::id)).contains("boss");
        assertThat(c.siguienteA(Set.of("m1", "m2", "boss"))).isEqualTo(Optional.empty());
    }
}
