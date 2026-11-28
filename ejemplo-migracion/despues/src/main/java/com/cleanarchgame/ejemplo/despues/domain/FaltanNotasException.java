package com.cleanarchgame.ejemplo.despues.domain;

/** Regla del boletín: no se cierra mientras una materia del curso no tenga notas. */
public class FaltanNotasException extends RuntimeException {

    public FaltanNotasException(Materia materia, Periodo periodo) {
        super(materia.nombre() + " no tiene notas en el período " + periodo.numero());
    }
}
