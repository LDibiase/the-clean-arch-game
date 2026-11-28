package com.cleanarchgame.ejemplo.antes.service;

import com.cleanarchgame.ejemplo.antes.model.Materia;
import com.cleanarchgame.ejemplo.antes.model.Nota;
import com.cleanarchgame.ejemplo.antes.util.Utils;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Cálculos del boletín y armado de cada materia para la respuesta. */
@Service
public class BoletinService {

    public BigDecimal calcularPromedio(List<Nota> notas) {
        BigDecimal suma = BigDecimal.ZERO;
        for (Nota nota : notas) {
            suma = suma.add(nota.getValor());
        }
        return Utils.dividir(suma, notas.size());
    }

    public Map<String, Object> armarMateria(Materia materia, List<Nota> notas) {
        BigDecimal promedio = calcularPromedio(notas);
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("materia", materia.getNombre());
        fila.put("promedio", promedio);
        fila.put("condicion", promedio.compareTo(new BigDecimal(6)) >= 0 ? "APROBADA" : "DESAPROBADA");
        return fila;
    }
}
