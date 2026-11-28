package com.cleanarchgame.domain;

public enum Efectividad {
    CRITICO(2),
    PARCIAL(1),
    ERROR(0);

    private final int danio;

    Efectividad(int danio) {
        this.danio = danio;
    }

    public int danio() {
        return danio;
    }
}
