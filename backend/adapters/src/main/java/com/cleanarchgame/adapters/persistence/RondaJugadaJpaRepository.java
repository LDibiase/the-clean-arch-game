package com.cleanarchgame.adapters.persistence;

import com.cleanarchgame.application.port.RegistroDeRondas;
import com.cleanarchgame.domain.Efectividad;
import com.cleanarchgame.domain.EstadoCombate;
import com.cleanarchgame.domain.RondaJugada;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adapter de persistencia del puerto {@link RegistroDeRondas} sobre Postgres. Exige una transacción abierta. Anotar
 * dos veces la misma ronda del mismo jugador lanza {@code DataIntegrityViolationException} dentro de {@code anotar}.
 */
@Repository
public class RondaJugadaJpaRepository implements RegistroDeRondas {

    private final RondaJugadaSpringDataRepository repository;

    public RondaJugadaJpaRepository(RondaJugadaSpringDataRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void anotar(RondaJugada ronda) {
        RondaJugadaEntity entity = new RondaJugadaEntity();
        entity.jugadorId = ronda.jugadorId();
        entity.ronda = ronda.ronda();
        entity.calabozo = ronda.calabozo();
        entity.enemigoId = ronda.enemigoId();
        entity.situacionId = ronda.situacionId();
        entity.hechizoId = ronda.hechizoId();
        entity.efectividad = ronda.efectividad().name();
        entity.estadoCombate = ronda.estadoCombate().name();
        entity.jugadaEn = ronda.jugadaEn();
        repository.saveAndFlush(entity);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public List<RondaJugada> deJugador(UUID jugadorId) {
        return repository.findByJugadorIdOrderByRondaAsc(jugadorId).stream()
                .map(e -> new RondaJugada(e.jugadorId, e.ronda, e.calabozo, e.enemigoId, e.situacionId,
                        e.hechizoId, Efectividad.valueOf(e.efectividad), EstadoCombate.valueOf(e.estadoCombate),
                        e.jugadaEn))
                .toList();
    }
}
