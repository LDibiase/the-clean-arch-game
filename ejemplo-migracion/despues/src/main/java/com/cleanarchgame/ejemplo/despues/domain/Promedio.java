package com.cleanarchgame.ejemplo.despues.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** El promedio de una materia: la media de sus notas con dos decimales, y la mitad se redondea hacia arriba. */
public record Promedio(BigDecimal valor) {

    private static final int DECIMALES = 2;
    private static final BigDecimal PARA_APROBAR = new BigDecimal(6);

    public static Promedio de(List<Nota> notas) {
        if (notas.isEmpty()) {
            throw new IllegalArgumentException("No hay promedio sin notas");
        }
        BigDecimal suma = notas.stream().map(Nota::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Promedio(suma.divide(BigDecimal.valueOf(notas.size()), DECIMALES, RoundingMode.HALF_UP));
    }

    public Condicion condicion() {
        return valor.compareTo(PARA_APROBAR) >= 0 ? Condicion.APROBADA : Condicion.DESAPROBADA;
    }
}
