package com.cleanarchgame.application.vista;

/** Hechizos lanzados y cuántos fueron de cada efectividad. */
public record VistaConteo(int lanzados, int criticos, int parciales, int errores, int porcentajeDeCriticos) {}
