package com.cleanarchgame.adapters.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cleanarchgame.adapters.contenido.CalabozoYamlRepository;
import com.cleanarchgame.domain.Calabozo;
import com.cleanarchgame.domain.Combate;
import com.cleanarchgame.domain.Partida;
import com.cleanarchgame.domain.ReglaVioladaException;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.flyway.autoconfigure.FlywayMigrationStrategy;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * La V2 aplicada sobre una base que ya tenía datos de la V1, como la de producción: Flyway aplica solo la V1, se
 * cargan filas con la forma de entonces y recién después corren las demás migraciones, antes de que arranque JPA.
 */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PartidaJpaRepository.class)
@Testcontainers
class MigracionV2Test {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    /** Una partida en medio de un combate contra el slime del calabozo 1, que iba por la ronda 4. */
    private static final UUID EN_COMBATE = UUID.randomUUID();
    private static final int RONDA_GUARDADA = 4;
    /** Una partida sin combate, como queda al bajar de calabozo. */
    private static final UUID SIN_COMBATE = UUID.randomUUID();

    @TestConfiguration
    static class ConDatosDeLaV1 {

        @Bean
        FlywayMigrationStrategy migrarDesdeUnaBaseConDatosDeLaV1() {
            return flyway -> {
                Flyway.configure().configuration(flyway.getConfiguration()).target("1").load().migrate();
                JdbcTemplate jdbc = new JdbcTemplate(flyway.getConfiguration().getDataSource());
                jdbc.update("""
                        insert into partida (jugador_id, apodo, calabozo_actual, enemigos_vencidos, camino_elegido,
                            terminada, combate_enemigo_id, combate_vida_enemigo, combate_corazones, combate_cursor,
                            combate_ronda, combate_orden_hechizos, combate_camino, combate_estado, version,
                            actualizada_en)
                        values (?, 'Ada', 1, '', null, false, 'c1-slime-sql', 2, 2, 1, ?, 'd,a,c,b', null,
                            'EN_CURSO', 6, now())""", EN_COMBATE, RONDA_GUARDADA);
                jdbc.update("""
                        insert into partida (jugador_id, apodo, calabozo_actual, enemigos_vencidos, terminada,
                            version, actualizada_en)
                        values (?, 'Bea', 2, '', false, 14, now())""", SIN_COMBATE);
                flyway.migrate();
            };
        }
    }

    @Autowired
    PartidaJpaRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    private int rondasJugadasEnLaBase(UUID jugadorId) {
        return jdbc.queryForObject("select rondas_jugadas from partida where jugador_id = ?", Integer.class,
                jugadorId);
    }

    @Test
    void la_v2_inicia_la_cuenta_con_la_ronda_del_combate_guardado_y_en_0_sin_combate() {
        assertThat(jdbc.queryForList("select version from flyway_schema_history order by installed_rank",
                String.class)).containsExactly("1", "2");

        assertThat(rondasJugadasEnLaBase(EN_COMBATE)).isEqualTo(RONDA_GUARDADA);
        assertThat(rondasJugadasEnLaBase(SIN_COMBATE)).isZero();
    }

    @Test
    void una_fila_que_no_nombra_la_columna_nueva_empieza_la_cuenta_en_0() {
        // Como la escribiría la versión anterior, que sigue atendiendo mientras arranca la nueva.
        UUID jugador = UUID.randomUUID();
        jdbc.update("""
                insert into partida (jugador_id, apodo, calabozo_actual, enemigos_vencidos, terminada, version,
                    actualizada_en)
                values (?, 'Cy', 1, '', false, 0, now())""", jugador);

        assertThat(rondasJugadasEnLaBase(jugador)).isZero();
    }

    @Test
    void una_partida_con_un_combate_en_curso_antes_de_la_v2_se_sigue_jugando() {
        Calabozo calabozo = new CalabozoYamlRepository().buscar(1);
        Partida partida = repository.buscar(EN_COMBATE).orElseThrow();
        Combate combate = partida.combateEn(calabozo).orElseThrow();
        assertThat(combate.ronda()).isEqualTo(RONDA_GUARDADA);
        assertThat(partida.rondasJugadas()).isEqualTo(RONDA_GUARDADA);

        // El próximo lanzamiento, con la ronda que el jugador tenía a la vista, se juega; uno de una ronda previa, no.
        String hechizo = combate.hechizosEnOrden(calabozo.enemigo(combate.enemigoId())).get(0).id();
        assertThatThrownBy(() -> partida.lanzarHechizo(RONDA_GUARDADA - 1, hechizo, calabozo, ids -> ids))
                .isInstanceOf(ReglaVioladaException.class);
        partida.lanzarHechizo(RONDA_GUARDADA, hechizo, calabozo, ids -> ids);

        assertThat(partida.rondasJugadas()).isEqualTo(RONDA_GUARDADA + 1);
    }
}
