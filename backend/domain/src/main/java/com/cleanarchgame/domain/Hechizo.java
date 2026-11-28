package com.cleanarchgame.domain;

public record Hechizo(String id, String nombre, Efectividad efectividad, String explicacion) {

    public Hechizo {
        Validacion.texto(id, "El id del hechizo");
        Validacion.texto(nombre, "El nombre del hechizo");
        Validacion.requerido(efectividad, "La efectividad del hechizo");
        Validacion.texto(explicacion, "La explicación del hechizo");
    }
}
