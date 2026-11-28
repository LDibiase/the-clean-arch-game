package com.cleanarchgame.ejemplo.despues.domain;

/** Regla del boletín: no se cierra dos veces. */
public class BoletinYaCerradoException extends RuntimeException {

    public BoletinYaCerradoException(Periodo periodo) {
        super("El boletín del período " + periodo.numero() + " ya está cerrado");
    }
}
