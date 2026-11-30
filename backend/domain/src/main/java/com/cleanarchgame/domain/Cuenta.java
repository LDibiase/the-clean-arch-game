package com.cleanarchgame.domain;

import java.time.Instant;
import java.util.UUID;

/** Credenciales de un jugador: su apodo y el hash de su contraseña (nunca la contraseña en sí). */
public record Cuenta(UUID jugadorId, String apodo, String hashDeContrasena, Instant creadaEn) {

    public static Cuenta nueva(UUID jugadorId, String apodo, String hashDeContrasena, Instant creadaEn) {
        Validacion.requerido(jugadorId, "El id del jugador");
        Validacion.requerido(hashDeContrasena, "El hash de la contraseña");
        Validacion.requerido(creadaEn, "La fecha de creación");
        return new Cuenta(jugadorId, Apodo.validar(apodo), hashDeContrasena, creadaEn);
    }

    /** El apodo tal como se compara para saber si ya está tomado. */
    public String apodoNormalizado() {
        return Apodo.normalizar(apodo);
    }

    public Cuenta conContrasena(String nuevoHash) {
        Validacion.requerido(nuevoHash, "El hash de la contraseña");
        return new Cuenta(jugadorId, apodo, nuevoHash, creadaEn);
    }
}
