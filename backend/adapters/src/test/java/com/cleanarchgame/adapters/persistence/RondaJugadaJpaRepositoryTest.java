package com.cleanarchgame.adapters.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cleanarchgame.domain.Efectividad;
import com.cleanarchgame.domain.EstadoCombate;
import com.cleanarchgame.domain.RondaJugada;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Import(RondaJugadaJpaRepository.class)
class RondaJugadaJpaRepositoryTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    private static final Instant JUGADA = Instant.parse("2026-03-04T05:06:07Z");

    @Autowired
    RondaJugadaJpaRepository repository;

    @Autowired
    EntityManager entityManager;

    private void recargar() {
        entityManager.flush();
        entityManager.clear();
    }

    private static RondaJugada ronda(UUID jugadorId, int numero) {
        return new RondaJugada(jugadorId, numero, 2, "c2-enemigo", "situacion-" + numero, "hechizo-" + numero,
                Efectividad.PARCIAL, EstadoCombate.EN_CURSO, JUGADA.plusSeconds(numero));
    }

    @Test
    void anota_y_recupera_una_ronda_con_todos_sus_campos() {
        UUID jugador = UUID.randomUUID();
        RondaJugada ronda = new RondaJugada(jugador, 7, 3, "jefe-final", "s9", "h4", Efectividad.CRITICO,
                EstadoCombate.GANADO, JUGADA);
        repository.anotar(ronda);

        recargar();

        assertThat(repository.deJugador(jugador)).containsExactly(ronda);
    }

    @Test
    void de_jugador_devuelve_solo_las_suyas_en_orden_de_ronda() {
        UUID ada = UUID.randomUUID();
        UUID bea = UUID.randomUUID();
        repository.anotar(ronda(ada, 3));
        repository.anotar(ronda(ada, 1));
        repository.anotar(ronda(bea, 2));
        repository.anotar(ronda(ada, 2));
        recargar();

        assertThat(repository.deJugador(ada)).extracting(RondaJugada::ronda).containsExactly(1, 2, 3);
        assertThat(repository.deJugador(UUID.randomUUID())).isEmpty();
    }

    @Test
    void anotar_dos_veces_la_misma_ronda_del_mismo_jugador_viola_la_unicidad_dentro_de_la_llamada() {
        UUID jugador = UUID.randomUUID();
        repository.anotar(ronda(jugador, 1));

        assertThatThrownBy(() -> repository.anotar(ronda(jugador, 1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void la_misma_ronda_de_otro_jugador_es_valida() {
        repository.anotar(ronda(UUID.randomUUID(), 1));
        repository.anotar(ronda(UUID.randomUUID(), 1));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void exige_una_transaccion_abierta() {
        assertThatThrownBy(() -> repository.deJugador(UUID.randomUUID()))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThatThrownBy(() -> repository.anotar(ronda(UUID.randomUUID(), 1)))
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}
