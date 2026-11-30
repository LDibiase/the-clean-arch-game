package com.cleanarchgame.application.vista;

import java.util.List;

/**
 * Resultado de lanzar un hechizo. {@code codigoArreglado} es null cuando la efectividad es ERROR.
 * {@code otrasOpciones} son los hechizos que no se eligieron; está vacía cuando la efectividad es ERROR.
 */
public record VistaRonda(String efectividad, String explicacion, String codigoArreglado, int danio,
        List<VistaOpcion> otrasOpciones, VistaPartida partida) {}
