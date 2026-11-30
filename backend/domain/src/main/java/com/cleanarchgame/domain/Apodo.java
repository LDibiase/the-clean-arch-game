package com.cleanarchgame.domain;

import java.util.Locale;

/** Reglas del apodo de un jugador: cómo se valida y cómo se compara. */
public final class Apodo {

    public static final int MAX = 20;

    private Apodo() {}

    /**
     * Devuelve el apodo sin los espacios en blanco de los bordes ({@link String#strip()}), o lanza
     * {@link DatoInvalidoException} si queda vacío, si pasa de {@value #MAX} tal como está o normalizado (la forma con la
     * que se compara también se guarda, y algunas letras crecen al pasar a minúscula: la İ con punto son dos
     * caracteres), o si tiene un carácter que no se ve o que se confunde con otro.
     */
    public static String validar(String apodo) {
        Validacion.requerido(apodo, "El apodo");
        String recortado = apodo.strip();
        if (recortado.isEmpty() || recortado.length() > MAX || normalizar(recortado).length() > MAX) {
            throw new DatoInvalidoException("El apodo debe tener entre 1 y " + MAX + " caracteres");
        }
        if (recortado.codePoints().anyMatch(Apodo::noSePuedeUsar)) {
            throw new DatoInvalidoException("El apodo tiene caracteres que no se pueden usar");
        }
        return recortado;
    }

    /** La forma con la que se comparan los apodos: sin espacios en blanco en los bordes y en minúsculas. */
    public static String normalizar(String apodo) {
        return apodo.strip().toLowerCase(Locale.ROOT);
    }

    /**
     * Los caracteres de control, de formato (como el espacio de ancho cero o el que invierte el sentido del texto), de
     * uso privado, sin asignar o sueltos de un par sustituto, y cualquier espacio que no sea el común: con ellos un
     * apodo no se ve, o se ve igual que otro, y el administrador podría reiniciar la cuenta equivocada.
     */
    private static boolean noSePuedeUsar(int caracter) {
        if (caracter == ' ') {
            return false;
        }
        return switch (Character.getType(caracter)) {
            case Character.CONTROL, Character.FORMAT, Character.SURROGATE, Character.PRIVATE_USE,
                    Character.UNASSIGNED, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR -> true;
            default -> Character.isWhitespace(caracter) || Character.isSpaceChar(caracter);
        };
    }
}
