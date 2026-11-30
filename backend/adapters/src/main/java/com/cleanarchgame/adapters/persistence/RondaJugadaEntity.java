package com.cleanarchgame.adapters.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Fila de la tabla {@code ronda_jugada}. Es un detalle de persistencia: el dominio no la conoce. */
@Entity
@Table(name = "ronda_jugada")
class RondaJugadaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    @Column(name = "jugador_id", nullable = false)
    UUID jugadorId;

    @Column(name = "ronda", nullable = false)
    int ronda;

    @Column(name = "calabozo", nullable = false)
    int calabozo;

    @Column(name = "enemigo_id", nullable = false)
    String enemigoId;

    @Column(name = "situacion_id", nullable = false)
    String situacionId;

    @Column(name = "hechizo_id", nullable = false)
    String hechizoId;

    @Column(name = "efectividad", nullable = false)
    String efectividad;

    @Column(name = "estado_combate", nullable = false)
    String estadoCombate;

    @Column(name = "jugada_en", nullable = false)
    Instant jugadaEn;

    protected RondaJugadaEntity() {
        // Requerido por JPA.
    }
}
