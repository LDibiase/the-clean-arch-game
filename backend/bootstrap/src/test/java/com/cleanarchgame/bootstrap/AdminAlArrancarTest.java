package com.cleanarchgame.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Lo que hace el backend al arrancar con un administrador configurado, contra Postgres real. La base ya tiene lo que
 * quedó de antes de reiniciar: una sesión de admin, una de un jugador y una cuenta que alguien registró con el apodo
 * que ahora es del admin. Lo siembra una tarea de arranque de este test que corre antes que todas las demás.
 */
@SpringBootTest(properties = {
        "juego.admin.apodo=" + AdminAlArrancarTest.ADMIN,
        "juego.admin.contrasena=" + AdminAlArrancarTest.CLAVE_DEL_ADMIN })
@Import(AdminAlArrancarTest.DeAntesDelReinicio.class)
@Testcontainers
class AdminAlArrancarTest {

    static final String ADMIN = "jefa";
    static final String CLAVE_DEL_ADMIN = "una-clave-larga-123";

    private static final String LOGGER_DEL_ARRANQUE = "com.cleanarchgame.bootstrap.AdminAlArrancar";
    private static final String CAPTURA = "avisos-al-arrancar";
    private static final UUID LA_JEFA = UUID.randomUUID();
    private static final UUID ANA = UUID.randomUUID();
    private static final String HASH_DE_LA_JEFA = "hash-de-la-cuenta-de-la-jefa";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    ListAppender<ILoggingEvent> avisos;

    @TestConfiguration
    static class DeAntesDelReinicio {

        /** El log del arranque, capturado desde antes de que corra cualquier tarea de arranque. */
        @Bean
        ListAppender<ILoggingEvent> avisosAlArrancar() {
            ListAppender<ILoggingEvent> avisos = new ListAppender<>();
            avisos.setName(CAPTURA);
            avisos.start();
            logger().addAppender(avisos);
            logger().setAdditive(false);
            return avisos;
        }

        /** Lo que quedó en la base antes de reiniciar. */
        @Bean
        @Order(Ordered.HIGHEST_PRECEDENCE)
        ApplicationRunner datosDeAntesDelReinicio(JdbcTemplate jdbc) {
            return argumentos -> {
                Instant ahora = Instant.now();
                cuenta(jdbc, LA_JEFA, "JeFa", HASH_DE_LA_JEFA, ahora);
                cuenta(jdbc, ANA, "Ana", "hash-de-ana", ahora);
                sesion(jdbc, "admin-de-antes", null, true, ahora, ahora.plus(Duration.ofHours(11)));
                sesion(jdbc, "ana-de-antes", ANA, false, ahora, ahora.plus(Duration.ofDays(29)));
            };
        }

        private static void cuenta(JdbcTemplate jdbc, UUID id, String apodo, String hash, Instant creada) {
            jdbc.update("insert into cuenta (jugador_id, apodo, apodo_normalizado, hash_contrasena, creada_en)"
                    + " values (?, ?, lower(?), ?, ?)", id, apodo, apodo, hash, Timestamp.from(creada));
        }

        private static void sesion(JdbcTemplate jdbc, String hash, UUID jugadorId, boolean esAdmin, Instant creada,
                Instant vence) {
            jdbc.update("insert into sesion (hash_token, jugador_id, es_admin, creada_en, vence_en)"
                    + " values (?, ?, ?, ?, ?)", hash, jugadorId, esAdmin, Timestamp.from(creada),
                    Timestamp.from(vence));
        }
    }

    @AfterAll
    static void liberarLog() {
        logger().detachAppender(CAPTURA);
        logger().setAdditive(true);
    }

    @Test
    void la_sesion_de_admin_de_antes_del_arranque_ya_no_esta_y_la_del_jugador_sigue() {
        assertThat(jdbc.queryForObject("select count(*) from sesion where es_admin", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from sesion where hash_token = ? and jugador_id = ?",
                Integer.class, "ana-de-antes", ANA)).isEqualTo(1);
    }

    @Test
    void avisa_una_sola_vez_que_la_cuenta_con_el_apodo_del_admin_no_puede_entrar_nombrando_solo_el_apodo() {
        assertThat(avisos.list).singleElement().satisfies(aviso -> {
            assertThat(aviso.getLevel()).isEqualTo(Level.WARN);
            assertThat(aviso.getFormattedMessage()).contains("JeFa")
                    .doesNotContain(CLAVE_DEL_ADMIN, HASH_DE_LA_JEFA, LA_JEFA.toString());
        });
    }

    private static Logger logger() {
        return (Logger) LoggerFactory.getLogger(LOGGER_DEL_ARRANQUE);
    }
}
