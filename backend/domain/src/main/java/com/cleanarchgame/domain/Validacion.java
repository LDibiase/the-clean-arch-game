package com.cleanarchgame.domain;

/** Chequeos de invariantes compartidos por los tipos del dominio. */
final class Validacion {

    private Validacion() {}

    static String texto(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(campo + " no puede ser nulo ni vacío");
        }
        return valor;
    }

    static <T> T requerido(T valor, String campo) {
        if (valor == null) {
            throw new IllegalArgumentException(campo + " no puede ser nulo");
        }
        return valor;
    }
}
