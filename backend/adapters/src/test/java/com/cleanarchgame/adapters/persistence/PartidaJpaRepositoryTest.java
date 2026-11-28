package com.cleanarchgame.adapters.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cleanarchgame.domain.Camino;
import com.cleanarchgame.domain.Combate;
import com.cleanarchgame.domain.EstadoCombate;
import com.cleanarchgame.domain.Partida;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PartidaJpaRepository.class)
@Testcontainers
class PartidaJpaRepositoryTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    @Autowired
    PartidaJpaRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entityManager;

    @Autowired
    PlatformTransactionManager transactionManager;

    private final UUID jugadorId = UUID.randomUUID();

    /** Los tests transaccionales hacen rollback solos; el de concurrencia confirma filas reales y las borra aquí. */
    @AfterEach
    void limpiar() {
        jdbc.update("delete from partida where jugador_id = ?", jugadorId);
    }

    /** Escribe en Postgres y vacía el contexto de persistencia, para que el siguiente buscar lea de la base. */
    private void recargar() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void la_migracion_de_flyway_creo_el_esquema() {
        Integer aplicadas = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where version = '1' and success", Integer.class);

        assertThat(aplicadas).isEqualTo(1);
    }

    @Test
    void guarda_y_recupera_partida_sin_combate() {
        repository.guardar(Partida.nueva(jugadorId, "Ada"));

        recargar();
        Partida recuperada = repository.buscar(jugadorId).orElseThrow();

        assertThat(recuperada.jugadorId()).isEqualTo(jugadorId);
        assertThat(recuperada.apodo()).isEqualTo("Ada");
        assertThat(recuperada.calabozoActual()).isEqualTo(1);
        assertThat(recuperada.enemigosVencidos()).isEmpty();
        assertThat(recuperada.combate()).isEmpty();
        assertThat(recuperada.caminoElegido()).isEmpty();
        assertThat(recuperada.terminada()).isFalse();
    }

    @Test
    void guarda_y_recupera_combate_en_curso() {
        Combate combate = Combate.rehidratar("jefe-final", 6, 3, 2, 5, List.of("c", "a", "b"),
                Camino.ESTRANGULAR, EstadoCombate.EN_CURSO);
        repository.guardar(Partida.rehidratar(jugadorId, "Ada", 2, Set.of("m1", "m2"), 5, combate, null, false));

        recargar();
        Partida recuperada = repository.buscar(jugadorId).orElseThrow();

        assertThat(recuperada.calabozoActual()).isEqualTo(2);
        assertThat(recuperada.enemigosVencidos()).containsExactlyInAnyOrder("m1", "m2");
        Combate recuperado = recuperada.combate().orElseThrow();
        assertThat(recuperado.enemigoId()).isEqualTo("jefe-final");
        assertThat(recuperado.vidaEnemigo()).isEqualTo(6);
        assertThat(recuperado.corazones()).isEqualTo(3);
        assertThat(recuperado.cursor()).isEqualTo(2);
        assertThat(recuperado.ronda()).isEqualTo(5);
        assertThat(recuperado.ordenHechizos()).containsExactly("c", "a", "b");
        assertThat(recuperado.camino()).isEqualTo(Camino.ESTRANGULAR);
        assertThat(recuperado.estado()).isEqualTo(EstadoCombate.EN_CURSO);
    }

    @Test
    void la_ronda_del_combate_se_guarda_en_su_columna_y_se_recupera() {
        Combate combate = Combate.rehidratar("m1", 2, 4, 1, 7, List.of("b", "a", "c"), null, EstadoCombate.EN_CURSO);
        repository.guardar(Partida.rehidratar(jugadorId, "Ada", 1, Set.of(), 7, combate, null, false));

        recargar();

        Integer enLaBase = jdbc.queryForObject(
                "select combate_ronda from partida where jugador_id = ?", Integer.class, jugadorId);
        assertThat(enLaBase).isEqualTo(7);
        assertThat(repository.buscar(jugadorId).orElseThrow().combate().orElseThrow().ronda()).isEqualTo(7);
    }

    @Test
    void sin_combate_la_ronda_queda_vacia() {
        Combate combate = Combate.rehidratar("m1", 2, 4, 1, 7, List.of("b", "a", "c"), null, EstadoCombate.EN_CURSO);
        repository.guardar(Partida.rehidratar(jugadorId, "Ada", 1, Set.of(), 7, combate, null, false));
        repository.guardar(Partida.rehidratar(jugadorId, "Ada", 2, Set.of(), 7, null, null, false));

        recargar();

        Integer enLaBase = jdbc.queryForObject(
                "select combate_ronda from partida where jugador_id = ?", Integer.class, jugadorId);
        assertThat(enLaBase).isNull();
    }

    @Test
    void la_cuenta_de_rondas_de_la_partida_se_guarda_y_se_recupera_sin_combate() {
        // Recién bajada de calabozo: no queda combate, pero la partida ya jugó 9 rondas.
        repository.guardar(Partida.rehidratar(jugadorId, "Ada", 2, Set.of(), 9, null, null, false));

        recargar();

        Integer enLaBase = jdbc.queryForObject(
                "select rondas_jugadas from partida where jugador_id = ?", Integer.class, jugadorId);
        assertThat(enLaBase).isEqualTo(9);
        Partida recuperada = repository.buscar(jugadorId).orElseThrow();
        assertThat(recuperada.combate()).isEmpty();
        assertThat(recuperada.rondasJugadas()).isEqualTo(9);
    }

    @Test
    void combate_esperando_camino_conserva_orden_vacio_y_sin_camino() {
        Combate combate = Combate.rehidratar("jefe-final", 6, 4, 3, 4, List.of(), null,
                EstadoCombate.ESPERANDO_CAMINO);
        repository.guardar(Partida.rehidratar(jugadorId, "Ada", 3, Set.of(), 4, combate, null, false));

        recargar();
        Combate recuperado = repository.buscar(jugadorId).orElseThrow().combate().orElseThrow();

        assertThat(recuperado.ordenHechizos()).isEmpty();
        assertThat(recuperado.camino()).isNull();
        assertThat(recuperado.estado()).isEqualTo(EstadoCombate.ESPERANDO_CAMINO);
    }

    @Test
    void guarda_y_recupera_partida_terminada_con_camino_elegido() {
        Combate ganado = Combate.rehidratar("jefe-final", 0, 2, 1, 9, List.of("a", "b"),
                Camino.REFACTOR_INTERNO, EstadoCombate.GANADO);
        repository.guardar(Partida.rehidratar(jugadorId, "Ada", 3, Set.of("jefe-final"), 9, ganado,
                Camino.REFACTOR_INTERNO, true));

        recargar();
        Partida recuperada = repository.buscar(jugadorId).orElseThrow();

        assertThat(recuperada.terminada()).isTrue();
        assertThat(recuperada.caminoElegido()).contains(Camino.REFACTOR_INTERNO);
        assertThat(recuperada.combate().orElseThrow().estado()).isEqualTo(EstadoCombate.GANADO);
    }

    @Test
    void buscar_inexistente_devuelve_vacio() {
        assertThat(repository.buscar(UUID.randomUUID())).isEmpty();
    }

    @Test
    void guardar_dos_veces_actualiza_en_lugar_de_duplicar() {
        repository.guardar(Partida.nueva(jugadorId, "Ada"));
        repository.guardar(Partida.rehidratar(jugadorId, "Ada", 2, Set.of(), 0, null, null, false));
        recargar();

        Integer filas = jdbc.queryForObject(
                "select count(*) from partida where jugador_id = ?", Integer.class, jugadorId);
        assertThat(filas).isEqualTo(1);
        assertThat(repository.buscar(jugadorId).orElseThrow().calabozoActual()).isEqualTo(2);
    }

    @Test
    void guardar_sin_combate_borra_el_combate_anterior() {
        Combate combate = Combate.rehidratar("m1", 4, 5, 0, 0, List.of("a", "b"), null, EstadoCombate.EN_CURSO);
        repository.guardar(Partida.rehidratar(jugadorId, "Ada", 1, Set.of(), 0, combate, null, false));
        repository.guardar(Partida.rehidratar(jugadorId, "Ada", 2, Set.of(), 0, null, null, false));

        recargar();
        assertThat(repository.buscar(jugadorId).orElseThrow().combate()).isEmpty();
    }

    @Test
    void guardar_registra_cuando_se_actualizo() {
        repository.guardar(Partida.nueva(jugadorId, "Ada"));
        entityManager.flush();
        jdbc.update("update partida set actualizada_en = '2000-01-01T00:00:00Z' where jugador_id = ?", jugadorId);
        entityManager.clear();
        repository.guardar(Partida.rehidratar(jugadorId, "Ada", 2, Set.of(), 0, null, null, false));
        entityManager.flush();

        Integer vieja = jdbc.queryForObject(
                "select count(*) from partida where jugador_id = ? and actualizada_en < '2001-01-01'",
                Integer.class, jugadorId);
        assertThat(vieja).isZero();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void buscar_y_guardar_exigen_una_transaccion_abierta() {
        Partida partida = Partida.nueva(jugadorId, "Ada");

        assertThatThrownBy(() -> repository.buscar(jugadorId)).isInstanceOf(IllegalTransactionStateException.class);
        assertThatThrownBy(() -> repository.guardar(partida)).isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void escritura_concurrente_falla() {
        TransactionTemplate primera = new TransactionTemplate(transactionManager);
        primera.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        TransactionTemplate segunda = new TransactionTemplate(transactionManager);
        segunda.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        primera.executeWithoutResult(s -> repository.guardar(Partida.nueva(jugadorId, "Ada")));

        assertThatThrownBy(() -> primera.executeWithoutResult(s1 -> {
            // La primera transacción lee la partida y, antes de que guarde, la segunda lee, guarda y confirma.
            repository.buscar(jugadorId).orElseThrow();
            segunda.executeWithoutResult(s2 -> {
                repository.buscar(jugadorId).orElseThrow();
                repository.guardar(Partida.rehidratar(jugadorId, "Ada", 2, Set.of(), 0, null, null, false));
            });
            repository.guardar(Partida.rehidratar(jugadorId, "Ada", 3, Set.of(), 0, null, null, false));
        })).isInstanceOf(ObjectOptimisticLockingFailureException.class);

        int calabozo = new TransactionTemplate(transactionManager)
                .execute(s -> repository.buscar(jugadorId).orElseThrow().calabozoActual());
        assertThat(calabozo).isEqualTo(2);
    }
}
