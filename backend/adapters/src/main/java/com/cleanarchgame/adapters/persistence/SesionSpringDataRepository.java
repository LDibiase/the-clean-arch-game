package com.cleanarchgame.adapters.persistence;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SesionSpringDataRepository extends JpaRepository<SesionEntity, String> {

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from SesionEntity s where s.jugadorId = :jugadorId")
    void borrarDe(UUID jugadorId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from SesionEntity s where s.venceEn <= :ahora")
    void borrarVencidas(Instant ahora);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from SesionEntity s where s.esAdmin = true")
    void borrarDeAdmin();
}
