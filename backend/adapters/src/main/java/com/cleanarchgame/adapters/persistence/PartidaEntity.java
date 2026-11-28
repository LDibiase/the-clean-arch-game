package com.cleanarchgame.adapters.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/**
 * Fila de la tabla {@code partida}. Es un detalle de persistencia: el dominio no la conoce. La versión para el
 * bloqueo optimista vive solo aquí.
 */
@Entity
@Table(name = "partida")
class PartidaEntity {

    @Id
    @Column(name = "jugador_id")
    UUID jugadorId;

    @Column(name = "apodo", nullable = false)
    String apodo;

    @Column(name = "calabozo_actual", nullable = false)
    int calabozoActual;

    /** Ids separados por coma; cadena vacía si no hay ninguno. */
    @Column(name = "enemigos_vencidos", nullable = false)
    String enemigosVencidos;

    @Column(name = "camino_elegido")
    String caminoElegido;

    @Column(name = "terminada", nullable = false)
    boolean terminada;

    /** La cuenta de rondas de toda la partida; se guarda aunque no haya combate, como recién bajada de calabozo. */
    @Column(name = "rondas_jugadas", nullable = false)
    int rondasJugadas;

    /** Hay combate si y solo si este campo no es nulo; el resto de las columnas del combate van con él. */
    @Column(name = "combate_enemigo_id")
    String combateEnemigoId;

    @Column(name = "combate_vida_enemigo")
    Integer combateVidaEnemigo;

    @Column(name = "combate_corazones")
    Integer combateCorazones;

    @Column(name = "combate_cursor")
    Integer combateCursor;

    @Column(name = "combate_ronda")
    Integer combateRonda;

    /** Ids separados por coma; puede ser vacío mientras el combate espera la elección de camino. */
    @Column(name = "combate_orden_hechizos")
    String combateOrdenHechizos;

    @Column(name = "combate_camino")
    String combateCamino;

    @Column(name = "combate_estado")
    String combateEstado;

    @Version
    @Column(name = "version", nullable = false)
    Long version;

    @Column(name = "actualizada_en", nullable = false)
    Instant actualizadaEn;

    protected PartidaEntity() {
        // Requerido por JPA.
    }

    PartidaEntity(UUID jugadorId) {
        this.jugadorId = jugadorId;
    }
}
