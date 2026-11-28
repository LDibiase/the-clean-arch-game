package com.cleanarchgame.ejemplo.despues.domain;

import java.math.BigDecimal;

/** Una nota, de 1 a 10. Un value object: no existe una Nota fuera de rango. */
public record Nota(BigDecimal valor) {

    private static final BigDecimal MINIMA = BigDecimal.ONE;
    private static final BigDecimal MAXIMA = BigDecimal.TEN;

    public Nota {
        if (valor == null || valor.compareTo(MINIMA) < 0 || valor.compareTo(MAXIMA) > 0) {
            throw new IllegalArgumentException("Una nota va de 1 a 10, y llegó " + valor);
        }
    }
}
