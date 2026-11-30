package com.cleanarchgame.application;

import java.util.UUID;

/** Se lanza cuando un caso de uso no encuentra el jugador o el calabozo que necesita. */
public class NoEncontradoException extends RuntimeException {

    public NoEncontradoException(String mensaje) {
        super(mensaje);
    }

    /**
     * No hay cuenta o partida con ese id: el administrador pidió un jugador que no es de nadie (o que se borró después
     * de verlo en la lista), o en la base quedó una cuenta sin su partida.
     */
    public static NoEncontradoException jugador(UUID jugadorId) {
        return new NoEncontradoException("No existe el jugador " + jugadorId);
    }
}
