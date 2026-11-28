package com.cleanarchgame.domain;

/**
 * Resultado de lanzar un hechizo. {@code codigoArreglado} es null cuando la efectividad es ERROR.
 * {@code danio} es la vida que el enemigo perdió realmente (vida antes menos vida después), no la nominal.
 */
public record ResultadoRonda(Efectividad efectividad, String explicacion, String codigoArreglado, int danio) {}
