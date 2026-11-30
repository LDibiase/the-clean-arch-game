package com.cleanarchgame.application;

/** Se lanza cuando el token no es el de una sesión abierta: falta, nunca existió, se cerró o venció. */
public class SesionInvalidaException extends RuntimeException {

    public SesionInvalidaException(String mensaje) {
        super(mensaje);
    }
}
