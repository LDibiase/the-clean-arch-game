package com.cleanarchgame.domain;

/** Reglas de la contraseña en texto plano, antes de hashearla. No se recorta: los espacios cuentan. */
public final class Contrasena {

    public static final int MIN = 8;
    public static final int MAX = 64;

    private Contrasena() {}

    public static void validar(String contrasena) {
        if (contrasena == null || contrasena.length() < MIN || contrasena.length() > MAX) {
            throw new DatoInvalidoException("La contraseña debe tener entre " + MIN + " y " + MAX + " caracteres");
        }
    }
}
