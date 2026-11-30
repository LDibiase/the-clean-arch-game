package com.cleanarchgame.domain;

/** Un hechizo de la situación que el jugador no eligió, con lo que habría pasado de elegirlo. */
public record OpcionNoElegida(String nombre, Efectividad efectividad, String explicacion) {}
