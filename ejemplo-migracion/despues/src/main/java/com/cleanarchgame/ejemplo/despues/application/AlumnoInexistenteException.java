package com.cleanarchgame.ejemplo.despues.application;

/** El caso de uso no encontró al alumno que le pidieron. */
public class AlumnoInexistenteException extends RuntimeException {

    public AlumnoInexistenteException(long alumnoId) {
        super("No existe el alumno " + alumnoId);
    }
}
