package com.cleanarchgame.application.vista;

import java.util.List;

public record VistaCalabozo(int numero, int total, String nombre, String introduccion,
        List<VistaEnemigo> enemigos) {}
