package com.cleanarchgame.ejemplo.despues.domain;

/** Se pidió un período que la escuela no tiene. */
public class PeriodoInvalidoException extends RuntimeException {

    public PeriodoInvalidoException() {
        super("El período tiene que ser 1, 2 o 3");
    }
}
