package com.cleanarchgame.ejemplo.antes.model;

import java.time.LocalDate;

/** El boletín cerrado de un alumno para un período. */
public class Boletin {

    private Long alumnoId;
    private Integer periodo;
    private LocalDate fechaCierre;

    public Long getAlumnoId() {
        return alumnoId;
    }

    public void setAlumnoId(Long alumnoId) {
        this.alumnoId = alumnoId;
    }

    public Integer getPeriodo() {
        return periodo;
    }

    public void setPeriodo(Integer periodo) {
        this.periodo = periodo;
    }

    public LocalDate getFechaCierre() {
        return fechaCierre;
    }

    public void setFechaCierre(LocalDate fechaCierre) {
        this.fechaCierre = fechaCierre;
    }
}
