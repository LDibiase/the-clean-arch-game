package com.cleanarchgame.adapters.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface PartidaSpringDataRepository extends JpaRepository<PartidaEntity, UUID> {
}
