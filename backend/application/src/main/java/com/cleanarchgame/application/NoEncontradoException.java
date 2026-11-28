package com.cleanarchgame.application;

import java.util.UUID;

/** Se lanza cuando un caso de uso no encuentra el jugador o el calabozo que necesita. */
public class NoEncontradoException extends RuntimeException {

    public NoEncontradoException(String mensaje) {
        super(mensaje);
    }

    /** El jugador no tiene partida: nunca se registró, o el navegador perdió su id y generó otro. */
    public static NoEncontradoException jugador(UUID jugadorId) {
        return new NoEncontradoException("No existe el jugador " + jugadorId);
    }
}
