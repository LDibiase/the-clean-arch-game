package com.cleanarchgame.ejemplo.despues.application.port;

import com.cleanarchgame.ejemplo.despues.domain.Boletin;
import com.cleanarchgame.ejemplo.despues.domain.Periodo;
import java.util.Optional;

/**
 * Puerto de salida: dónde están los boletines. Lo declara la capa de aplicación, en palabras de la escuela y sin
 * tablas ni SQL; afuera, un adapter lo implementa.
 */
public interface BoletinRepository {

    /**
     * El boletín del alumno en ese período, con todas las materias de su curso y sus notas. Vacío si el alumno no
     * existe.
     */
    Optional<Boletin> buscar(long alumnoId, Periodo periodo);

    /** Guarda un boletín recién cerrado: la fecha de cierre y el promedio y la condición de cada materia. */
    void guardar(Boletin boletin);
}
