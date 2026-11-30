package com.cleanarchgame.application;

import com.cleanarchgame.domain.Apodo;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * El administrador que define la configuración del servidor. No es un jugador ni tiene cuenta: su apodo queda
 * reservado y se guarda normalizado, y su contraseña se compara tal cual, en tiempo constante.
 */
public record CredencialesDeAdmin(String apodo, String contrasena) {

    public CredencialesDeAdmin {
        apodo = Apodo.normalizar(Apodo.validar(apodo));
        if (contrasena == null) {
            throw new IllegalArgumentException("La contraseña del administrador no puede ser nula");
        }
    }

    /** Si el apodo, comparado como se comparan los apodos, es el del administrador. */
    public boolean esSuApodo(String otro) {
        return Apodo.normalizar(otro).equals(apodo);
    }

    /** Lo que tarda depende del largo del intento, no de cuántos caracteres acierta ni del largo de la contraseña. */
    public boolean esSuContrasena(String intento) {
        return MessageDigest.isEqual(intento.getBytes(StandardCharsets.UTF_8),
                contrasena.getBytes(StandardCharsets.UTF_8));
    }

    /** Sin la contraseña, para que se pueda loguear sin filtrarla. */
    @Override
    public String toString() {
        return "CredencialesDeAdmin[apodo=" + apodo + ", contrasena=***]";
    }
}
