package com.cleanarchgame.domain;

/** Se lanza cuando una operacion viola una regla del juego. */
public class ReglaVioladaException extends RuntimeException {

    public ReglaVioladaException(String mensaje) {
        super(mensaje);
    }
}
