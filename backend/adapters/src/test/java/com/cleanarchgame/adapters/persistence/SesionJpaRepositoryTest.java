package com.cleanarchgame.adapters.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cleanarchgame.domain.Cuenta;
import com.cleanarchgame.domain.Sesion;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Import({SesionJpaRepository.class, CuentaJpaRepository.class})
class SesionJpaRepositoryTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    private static final Instant AHORA = Instant.parse("2026-06-01T12:00:00Z");

    @Autowired
    SesionJpaRepository repository;

    @Autowired
    CuentaJpaRepository cuentas;

    @Autowired
    EntityManager entityManager;

    private void recargar() {
        entityManager.flush();
        entityManager.clear();
    }

    private UUID jugadorConCuenta(String apodo) {
        Cuenta cuenta = Cuenta.nueva(UUID.randomUUID(), apodo, "hash", AHORA);
        cuentas.guardar(cuenta);
        return cuenta.jugadorId();
    }

    private static Sesion sesion(String hash, UUID jugadorId, Instant venceEn) {
        return new Sesion(hash, jugadorId, false, AHORA.minusSeconds(60), venceEn);
    }

    private static Sesion deAdmin(String hash, Instant venceEn) {
        return new Sesion(hash, null, true, AHORA.minusSeconds(60), venceEn);
    }

    @Test
    void guarda_y_recupera_una_sesion_de_jugador_y_una_de_admin() {
        UUID ada = jugadorConCuenta("Ada");
        Sesion deJugador = Sesion.deJugador("a".repeat(64), ada, AHORA);
        Sesion admin = Sesion.deAdmin("b".repeat(64), AHORA);
        repository.guardar(deJugador);
        repository.guardar(admin);

        recargar();

        assertThat(repository.buscar(deJugador.hashDeToken())).contains(deJugador);
        assertThat(repository.buscar(admin.hashDeToken())).contains(admin);
        assertThat(repository.buscar("c".repeat(64))).isEmpty();
    }

    @Test
    void borrar_quita_solo_esa_sesion_y_no_falla_si_no_existe() {
        UUID ada = jugadorConCuenta("Ada");
        repository.guardar(sesion("h1", ada, AHORA.plusSeconds(60)));
        repository.guardar(sesion("h2", ada, AHORA.plusSeconds(60)));
        recargar();

        repository.borrar("h1");
        repository.borrar("no-existe");
        recargar();

        assertThat(repository.buscar("h1")).isEmpty();
        assertThat(repository.buscar("h2")).isPresent();
    }

    @Test
    void borrar_de_un_jugador_no_toca_las_sesiones_de_otro_ni_la_de_admin() {
        UUID ada = jugadorConCuenta("Ada");
        UUID bea = jugadorConCuenta("Bea");
        repository.guardar(sesion("ada-1", ada, AHORA.plusSeconds(60)));
        repository.guardar(sesion("ada-vencida", ada, AHORA.minusSeconds(1)));
        repository.guardar(sesion("bea-1", bea, AHORA.plusSeconds(60)));
        repository.guardar(deAdmin("admin-1", AHORA.plusSeconds(60)));
        recargar();

        repository.borrarDe(ada);
        recargar();

        assertThat(repository.buscar("ada-1")).isEmpty();
        assertThat(repository.buscar("ada-vencida")).isEmpty();
        assertThat(repository.buscar("bea-1")).isPresent();
        assertThat(repository.buscar("admin-1")).isPresent();
    }

    @Test
    void borrar_vencidas_quita_las_de_cualquier_jugador_y_la_de_admin_y_respeta_las_vigentes() {
        UUID ada = jugadorConCuenta("Ada");
        UUID bea = jugadorConCuenta("Bea");
        repository.guardar(sesion("ada-vencida", ada, AHORA.minusSeconds(1)));
        repository.guardar(sesion("bea-vencida", bea, AHORA));
        repository.guardar(deAdmin("admin-vencida", AHORA.minusSeconds(5)));
        repository.guardar(sesion("ada-vigente", ada, AHORA.plusSeconds(1)));
        repository.guardar(deAdmin("admin-vigente", AHORA.plusSeconds(1)));
        recargar();

        repository.borrarVencidas(AHORA);
        recargar();

        assertThat(repository.buscar("ada-vencida")).isEmpty();
        assertThat(repository.buscar("bea-vencida")).isEmpty();
        assertThat(repository.buscar("admin-vencida")).isEmpty();
        assertThat(repository.buscar("ada-vigente")).isPresent();
        assertThat(repository.buscar("admin-vigente")).isPresent();
    }

    @Test
    void borrar_de_admin_quita_todas_las_del_admin_vigentes_o_no_y_deja_las_de_los_jugadores() {
        UUID ada = jugadorConCuenta("Ada");
        repository.guardar(sesion("ada-vigente", ada, AHORA.plusSeconds(60)));
        repository.guardar(sesion("ada-vencida", ada, AHORA.minusSeconds(1)));
        repository.guardar(deAdmin("admin-vigente", AHORA.plusSeconds(60)));
        repository.guardar(deAdmin("admin-vencida", AHORA.minusSeconds(1)));
        recargar();

        repository.borrarDeAdmin();
        recargar();

        assertThat(repository.buscar("admin-vigente")).isEmpty();
        assertThat(repository.buscar("admin-vencida")).isEmpty();
        assertThat(repository.buscar("ada-vigente")).isPresent();
        assertThat(repository.buscar("ada-vencida")).isPresent();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void exige_una_transaccion_abierta() {
        assertThatThrownBy(() -> repository.buscar("h")).isInstanceOf(IllegalTransactionStateException.class);
        assertThatThrownBy(() -> repository.borrarVencidas(AHORA)).isInstanceOf(IllegalTransactionStateException.class);
        assertThatThrownBy(() -> repository.borrarDeAdmin()).isInstanceOf(IllegalTransactionStateException.class);
    }
}
