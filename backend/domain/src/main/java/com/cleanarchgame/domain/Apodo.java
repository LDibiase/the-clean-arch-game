package com.cleanarchgame.domain;

import java.util.Locale;

/** Reglas del apodo de un jugador: cómo se valida y cómo se compara. */
public final class Apodo {

    public static final int MAX = 20;

    private Apodo() {}

    /** Devuelve el apodo recortado, o lanza {@link DatoInvalidoException} si queda vacío o pasa de {@value #MAX}. */
    public static String validar(String apodo) {
        Validacion.requerido(apodo, "El apodo");
        String recortado = apodo.trim();
        if (recortado.isEmpty() || recortado.length() > MAX) {
            throw new DatoInvalidoException("El apodo debe tener entre 1 y " + MAX + " caracteres");
        }
        return recortado;
    }

    /** La forma con la que se comparan los apodos: sin espacios en los bordes y en minúsculas. */
    public static String normalizar(String apodo) {
        return apodo.trim().toLowerCase(Locale.ROOT);
    }
}
