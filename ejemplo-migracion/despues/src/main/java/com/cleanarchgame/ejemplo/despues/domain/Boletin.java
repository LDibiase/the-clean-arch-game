package com.cleanarchgame.ejemplo.despues.domain;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * El boletín de un alumno en un período: las materias de su curso con sus notas, y si ya se cerró. Cuida sus propias
 * reglas: no se cierra dos veces ni con una materia sin notas.
 */
public class Boletin {

    private final Alumno alumno;
    private final Periodo periodo;
    private final Map<Materia, List<Nota>> notasPorMateria;
    private LocalDate fechaCierre;

    /**
     * @param notasPorMateria todas las materias del curso, en orden, cada una con sus notas del período (puede no
     *     tener ninguna todavía)
     * @param fechaCierre cuándo se cerró, o {@code null} si todavía está abierto
     */
    public Boletin(Alumno alumno, Periodo periodo, Map<Materia, List<Nota>> notasPorMateria, LocalDate fechaCierre) {
        this.alumno = alumno;
        this.periodo = periodo;
        this.notasPorMateria = Collections.unmodifiableMap(new LinkedHashMap<>(notasPorMateria));
        this.fechaCierre = fechaCierre;
    }

    public void cerrar(LocalDate fecha) {
        if (estaCerrado()) {
            throw new BoletinYaCerradoException(periodo);
        }
        notasPorMateria.forEach((materia, notas) -> {
            if (notas.isEmpty()) {
                throw new FaltanNotasException(materia, periodo);
            }
        });
        fechaCierre = fecha;
    }

    /** El promedio de cada materia, en el orden del curso. Un boletín cerrado siempre tiene todas las notas. */
    public Map<Materia, Promedio> promedios() {
        Map<Materia, Promedio> promedios = new LinkedHashMap<>();
        notasPorMateria.forEach((materia, notas) -> promedios.put(materia, Promedio.de(notas)));
        return promedios;
    }

    public boolean estaCerrado() {
        return fechaCierre != null;
    }

    public Optional<LocalDate> fechaCierre() {
        return Optional.ofNullable(fechaCierre);
    }

    public Alumno alumno() {
        return alumno;
    }

    public Periodo periodo() {
        return periodo;
    }
}
