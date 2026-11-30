package com.cleanarchgame.adapters.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Fila de la tabla {@code cuenta}. Es un detalle de persistencia: el dominio no la conoce. */
@Entity
@Table(name = "cuenta")
class CuentaEntity {

    @Id
    @Column(name = "jugador_id")
    UUID jugadorId;

    @Column(name = "apodo", nullable = false)
    String apodo;

    @Column(name = "apodo_normalizado", nullable = false)
    String apodoNormalizado;

    @Column(name = "hash_contrasena", nullable = false)
    String hashContrasena;

    @Column(name = "creada_en", nullable = false)
    Instant creadaEn;

    protected CuentaEntity() {
        // Requerido por JPA.
    }

    CuentaEntity(UUID jugadorId) {
        this.jugadorId = jugadorId;
    }
}
