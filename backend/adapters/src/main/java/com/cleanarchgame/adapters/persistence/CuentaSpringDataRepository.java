package com.cleanarchgame.adapters.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface CuentaSpringDataRepository extends JpaRepository<CuentaEntity, UUID> {

    Optional<CuentaEntity> findByApodoNormalizado(String apodoNormalizado);

    /** El fragmento ya viene con {@code %}, {@code _} y {@code \} escapados; {@code offset} es de filas. */
    @Query(value = """
            select * from cuenta where apodo_normalizado like '%' || :fragmento || '%' escape '\\'
            order by apodo_normalizado offset :desde limit :cuantas""", nativeQuery = true)
    List<CuentaEntity> buscarPorFragmento(String fragmento, int desde, int cuantas);
}
