package com.cleanarchgame.application.vista;

import java.util.List;

/** Los hechizos vienen en el orden en que se muestran al jugador. */
public record VistaSituacion(String contexto, String codigo, List<VistaHechizo> hechizos) {}
