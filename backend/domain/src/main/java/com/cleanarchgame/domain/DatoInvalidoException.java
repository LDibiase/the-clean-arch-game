package com.cleanarchgame.domain;

/** Se lanza cuando un dato que entrega el jugador (hoy, el apodo) no cumple las reglas. Es un error del cliente. */
public class DatoInvalidoException extends IllegalArgumentException {

    public DatoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
