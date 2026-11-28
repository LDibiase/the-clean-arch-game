package com.cleanarchgame.application.vista;

/** Resultado de lanzar un hechizo. {@code codigoArreglado} es null cuando la efectividad es ERROR. */
public record VistaRonda(String efectividad, String explicacion, String codigoArreglado, int danio,
        VistaPartida partida) {}
