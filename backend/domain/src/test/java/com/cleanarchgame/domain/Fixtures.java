package com.cleanarchgame.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Fábricas de contenido válido para los tests.
 *
 * <p>Los hechizos de toda situación válida tienen ids fijos, y otros tests dependen de ello:
 * "a" = CRITICO, "b" = PARCIAL, "c" = ERROR.
 */
public final class Fixtures {

    private Fixtures() {}

    public static List<Hechizo> hechizos() {
        return List.of(
                new Hechizo("a", "Hechizo critico", Efectividad.CRITICO, "Explicacion critica"),
                new Hechizo("b", "Hechizo parcial", Efectividad.PARCIAL, "Explicacion parcial"),
                new Hechizo("c", "Hechizo erroneo", Efectividad.ERROR, "Explicacion erronea"));
    }

    public static Situacion situacion(String id) {
        return new Situacion(id, "contexto " + id, "codigo " + id, "codigo arreglado " + id, null, hechizos());
    }

    public static Situacion situacionDeCamino(String id, Camino camino) {
        return new Situacion(id, "contexto " + id, "codigo " + id, "codigo arreglado " + id, camino, hechizos());
    }

    public static Enemigo menor(String id) {
        return enemigo(id, TipoEnemigo.MENOR, 3);
    }

    public static Enemigo boss(String id) {
        return enemigo(id, TipoEnemigo.BOSS, 6);
    }

    public static Enemigo bossFinal(String id) {
        List<Situacion> situaciones = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            situaciones.add(situacion(id + "-s" + i));
        }
        for (Camino camino : Camino.values()) {
            for (int i = 1; i <= 3; i++) {
                situaciones.add(situacionDeCamino(id + "-" + camino.name() + "-" + i, camino));
            }
        }
        return new Enemigo(id, "Enemigo " + id, TipoEnemigo.BOSS_FINAL, "concepto " + id, situaciones);
    }

    /** Calabozo con los menores "m1", "m2" y el boss "boss". */
    public static Calabozo calabozo(int numero) {
        return new Calabozo(numero, "Calabozo " + numero, "introduccion " + numero,
                List.of(menor("m1"), menor("m2"), boss("boss")));
    }

    /** Calabozo con los menores "m1", "m2" y el boss final "boss-final". */
    public static Calabozo calabozoFinal(int numero) {
        return new Calabozo(numero, "Calabozo " + numero, "introduccion " + numero,
                List.of(menor("m1"), menor("m2"), bossFinal("boss-final")));
    }

    /** Menor cuyas 3 situaciones tienen hechizos con ids propios: "<id>-s<n>-a" (CRITICO), "-b" (PARCIAL), "-c" (ERROR). */
    public static Enemigo menorConHechizosPropios(String id) {
        List<Situacion> situaciones = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            String situacionId = id + "-s" + i;
            List<Hechizo> hechizos = List.of(
                    new Hechizo(situacionId + "-a", "Hechizo critico", Efectividad.CRITICO, "Explicacion critica"),
                    new Hechizo(situacionId + "-b", "Hechizo parcial", Efectividad.PARCIAL, "Explicacion parcial"),
                    new Hechizo(situacionId + "-c", "Hechizo erroneo", Efectividad.ERROR, "Explicacion erronea"));
            situaciones.add(new Situacion(situacionId, "contexto " + situacionId, "codigo " + situacionId,
                    "codigo arreglado " + situacionId, null, hechizos));
        }
        return new Enemigo(id, "Enemigo " + id, TipoEnemigo.MENOR, "concepto " + id, situaciones);
    }

    /**
     * Boss final cuyas situaciones tienen hechizos con ids propios ("<situacion>-a" CRITICO, "-b" PARCIAL,
     * "-c" ERROR). Situaciones comunes: "<id>-s1".."-s4"; de camino: "<id>-<CAMINO>-1".."-3".
     */
    public static Enemigo bossFinalConHechizosPropios(String id) {
        List<Situacion> situaciones = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            situaciones.add(situacionConHechizosPropios(id + "-s" + i, null));
        }
        for (Camino camino : Camino.values()) {
            for (int i = 1; i <= 3; i++) {
                situaciones.add(situacionConHechizosPropios(id + "-" + camino.name() + "-" + i, camino));
            }
        }
        return new Enemigo(id, "Enemigo " + id, TipoEnemigo.BOSS_FINAL, "concepto " + id, situaciones);
    }

    /** Un menor cuya primera situación tiene, en este orden del contenido: e1 ERROR, c CRITICO, p PARCIAL, e2 ERROR. */
    public static Enemigo menorConCuatroHechizos(String id) {
        List<Hechizo> hechizos = List.of(
                new Hechizo("e1", "Hechizo erroneo 1", Efectividad.ERROR, "Explicacion erronea 1"),
                new Hechizo("c", "Hechizo critico", Efectividad.CRITICO, "Explicacion critica"),
                new Hechizo("p", "Hechizo parcial", Efectividad.PARCIAL, "Explicacion parcial"),
                new Hechizo("e2", "Hechizo erroneo 2", Efectividad.ERROR, "Explicacion erronea 2"));
        List<Situacion> situaciones = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            String sid = id + "-s" + i;
            situaciones.add(new Situacion(sid, "contexto " + sid, "codigo " + sid, "codigo arreglado " + sid, null,
                    hechizos));
        }
        return new Enemigo(id, "Enemigo " + id, TipoEnemigo.MENOR, "concepto " + id, situaciones);
    }

    private static Situacion situacionConHechizosPropios(String situacionId, Camino camino) {
        List<Hechizo> hechizos = List.of(
                new Hechizo(situacionId + "-a", "Hechizo critico", Efectividad.CRITICO, "Explicacion critica"),
                new Hechizo(situacionId + "-b", "Hechizo parcial", Efectividad.PARCIAL, "Explicacion parcial"),
                new Hechizo(situacionId + "-c", "Hechizo erroneo", Efectividad.ERROR, "Explicacion erronea"));
        return new Situacion(situacionId, "contexto " + situacionId, "codigo " + situacionId,
                "codigo arreglado " + situacionId, camino, hechizos);
    }

    private static Enemigo enemigo(String id, TipoEnemigo tipo, int cantidadSituaciones) {
        List<Situacion> situaciones = new ArrayList<>();
        for (int i = 1; i <= cantidadSituaciones; i++) {
            situaciones.add(situacion(id + "-s" + i));
        }
        return new Enemigo(id, "Enemigo " + id, tipo, "concepto " + id, situaciones);
    }
}
