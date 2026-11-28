package com.cleanarchgame.application;

/** Se lanza cuando un caso de uso no encuentra el jugador o el calabozo que necesita. */
public class NoEncontradoException extends RuntimeException {

    public NoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
