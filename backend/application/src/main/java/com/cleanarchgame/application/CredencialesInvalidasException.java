package com.cleanarchgame.application;

/** Se lanza cuando no se puede entrar con el apodo y la contraseña dados. No dice cuál de los dos falló. */
public class CredencialesInvalidasException extends RuntimeException {

    public CredencialesInvalidasException(String mensaje) {
        super(mensaje);
    }
}
