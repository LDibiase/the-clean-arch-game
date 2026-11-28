package com.cleanarchgame.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Una situación de código con sus hechizos posibles. {@code camino} es null salvo en la fase final del boss final. */
public record Situacion(
        String id,
        String contexto,
        String codigo,
        String codigoArreglado,
        Camino camino,
        List<Hechizo> hechizos) {

    public Situacion {
        Validacion.texto(id, "El id de la situación");
        Validacion.texto(contexto, "El contexto de la situación " + id);
        Validacion.texto(codigo, "El código de la situación " + id);
        Validacion.texto(codigoArreglado, "El código arreglado de la situación " + id);
        Validacion.requerido(hechizos, "Los hechizos de la situación " + id);
        hechizos = List.copyOf(hechizos);
        if (hechizos.size() < 3 || hechizos.size() > 4) {
            throw new IllegalArgumentException(
                    "La situación " + id + " requiere entre 3 y 4 hechizos, tiene " + hechizos.size());
        }
        Set<String> ids = new HashSet<>();
        for (Hechizo hechizo : hechizos) {
            if (!ids.add(hechizo.id())) {
                throw new IllegalArgumentException(
                        "La situación " + id + " repite el id de hechizo " + hechizo.id());
            }
        }
        if (hechizos.stream().noneMatch(h -> h.efectividad() == Efectividad.CRITICO)) {
            throw new IllegalArgumentException("La situación " + id + " requiere al menos un hechizo CRITICO");
        }
        if (hechizos.stream().noneMatch(h -> h.efectividad() == Efectividad.ERROR)) {
            throw new IllegalArgumentException("La situación " + id + " requiere al menos un hechizo ERROR");
        }
    }

    public Hechizo hechizo(String idHechizo) {
        return hechizos.stream()
                .filter(h -> h.id().equals(idHechizo))
                .findFirst()
                .orElseThrow(() -> new ReglaVioladaException(
                        "La situación " + id + " no tiene ese hechizo"));
    }
}
