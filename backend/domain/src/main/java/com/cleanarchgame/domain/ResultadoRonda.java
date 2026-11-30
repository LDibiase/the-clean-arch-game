package com.cleanarchgame.domain;

import java.util.List;

/**
 * Resultado de lanzar un hechizo. {@code codigoArreglado} es null cuando la efectividad es ERROR.
 * {@code danio} es la vida que el enemigo perdió realmente (vida antes menos vida después), no la nominal.
 * {@code otrasOpciones} son los hechizos que el jugador no eligió: CRITICO, luego PARCIAL, luego ERROR, y dentro de
 * cada grupo en el orden del contenido. Queda vacía cuando la efectividad es ERROR.
 */
public record ResultadoRonda(Efectividad efectividad, String explicacion, String codigoArreglado, int danio,
        List<OpcionNoElegida> otrasOpciones) {

    public ResultadoRonda {
        otrasOpciones = List.copyOf(otrasOpciones);
    }
}
