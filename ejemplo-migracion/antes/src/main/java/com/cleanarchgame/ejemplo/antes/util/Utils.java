package com.cleanarchgame.ejemplo.antes.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/** Funciones de uso general. */
public class Utils {

    public static BigDecimal dividir(BigDecimal dividendo, int divisor) {
        return dividendo.divide(new BigDecimal(divisor), 2, RoundingMode.HALF_UP);
    }

    public static Integer aEntero(String valor) {
        try {
            return Integer.valueOf(valor);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String formatearFecha(LocalDate fecha) {
        return fecha.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
    }

    public static Map<String, Object> error(String error, String mensaje) {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("error", error);
        respuesta.put("mensaje", mensaje);
        return respuesta;
    }
}
