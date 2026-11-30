package com.cleanarchgame.adapters.web;

/**
 * Lo que los controllers revisan de un campo antes de llamar a un caso de uso: que venga y que no sea enorme. Las reglas
 * de cada valor (largo de un apodo, de una contraseña) son del dominio; esto solo evita procesar o repetir en un error
 * un texto que ningún campo legítimo de la API puede tener.
 */
final class Campos {

    /** Ningún campo de la API llega a esto: los ids del contenido, el apodo y la contraseña son mucho más cortos. */
    static final int LARGO_MAXIMO = 100;

    private Campos() {}

    /** El valor tal cual llegó; {@code null} es que falta el campo. */
    static String requerido(String valor, String campo) {
        if (valor == null) {
            throw falta(campo);
        }
        return acotado(valor, campo);
    }

    /** Como {@link #requerido}, y un valor en blanco también cuenta como que falta. */
    static String noVacio(String valor, String campo) {
        if (valor != null && valor.isBlank()) {
            throw falta(campo);
        }
        return requerido(valor, campo);
    }

    static int requerido(Integer valor, String campo) {
        if (valor == null) {
            throw falta(campo);
        }
        return valor;
    }

    /** Un campo opcional: {@code null} pasa, pero si viene no puede ser más largo que {@value #LARGO_MAXIMO}. */
    static String acotado(String valor, String campo) {
        if (valor != null && valor.length() > LARGO_MAXIMO) {
            throw new DatosInvalidosException("El campo " + campo + " es demasiado largo");
        }
        return valor;
    }

    private static DatosInvalidosException falta(String campo) {
        return new DatosInvalidosException("Falta el campo " + campo);
    }
}
