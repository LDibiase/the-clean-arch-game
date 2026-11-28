package com.cleanarchgame.ejemplo.despues.domain;

/** Un período del año lectivo: la escuela tiene tres trimestres. */
public record Periodo(int numero) {

    private static final int TRIMESTRES = 3;

    public Periodo {
        if (numero < 1 || numero > TRIMESTRES) {
            throw new PeriodoInvalidoException();
        }
    }
}
