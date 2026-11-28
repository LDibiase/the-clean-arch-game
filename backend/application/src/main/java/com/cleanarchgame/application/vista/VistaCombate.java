package com.cleanarchgame.application.vista;

/** {@code situacion} es null salvo que el combate esté EN_CURSO. */
public record VistaCombate(String enemigoId, int vidaEnemigo, int vidaMaxima, int corazones,
        int corazonesMaximos, String estado, VistaSituacion situacion) {}
