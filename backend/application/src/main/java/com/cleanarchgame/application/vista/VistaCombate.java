package com.cleanarchgame.application.vista;

/**
 * {@code situacion} es null salvo que el combate esté EN_CURSO. {@code ronda} es la que el cliente devuelve al lanzar
 * un hechizo: así el servidor reconoce un pedido repetido y no lo juega contra la situación siguiente.
 */
public record VistaCombate(String enemigoId, int vidaEnemigo, int vidaMaxima, int corazones,
        int corazonesMaximos, String estado, int ronda, VistaSituacion situacion) {}
