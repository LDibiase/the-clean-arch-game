package com.cleanarchgame.adapters.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface RondaJugadaSpringDataRepository extends JpaRepository<RondaJugadaEntity, Long> {

    List<RondaJugadaEntity> findByJugadorIdOrderByRondaAsc(UUID jugadorId);
}
