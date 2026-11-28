package com.cleanarchgame.domain;

/** Resultado de lanzar un hechizo. {@code codigoArreglado} es null cuando la efectividad es ERROR. */
public record ResultadoRonda(Efectividad efectividad, String explicacion, String codigoArreglado, int danio) {}
