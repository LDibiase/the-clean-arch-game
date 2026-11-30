package com.cleanarchgame.adapters.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Fila de la tabla {@code sesion}. Es un detalle de persistencia: el dominio no la conoce. */
@Entity
@Table(name = "sesion")
class SesionEntity {

    @Id
    @Column(name = "hash_token")
    String hashToken;

    /** Null en las sesiones del admin. */
    @Column(name = "jugador_id")
    UUID jugadorId;

    @Column(name = "es_admin", nullable = false)
    boolean esAdmin;

    @Column(name = "creada_en", nullable = false)
    Instant creadaEn;

    @Column(name = "vence_en", nullable = false)
    Instant venceEn;

    protected SesionEntity() {
        // Requerido por JPA.
    }

    SesionEntity(String hashToken) {
        this.hashToken = hashToken;
    }
}
