package com.cleanarchgame.adapters.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.cleanarchgame.domain.Cuenta;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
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
@Import(CuentaJpaRepository.class)
class CuentaJpaRepositoryTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    private static final Instant CREADA = Instant.parse("2026-01-02T03:04:05Z");

    @Autowired
    CuentaJpaRepository repository;

    @Autowired
    EntityManager entityManager;

    private void recargar() {
        entityManager.flush();
        entityManager.clear();
    }

    private Cuenta cuenta(String apodo) {
        return Cuenta.nueva(UUID.randomUUID(), apodo, "hash-de-" + apodo, CREADA);
    }

    @Test
    void guarda_y_recupera_una_cuenta_por_id_y_por_apodo_normalizado() {
        Cuenta ada = cuenta("Ada");
        repository.guardar(ada);

        recargar();

        assertThat(repository.buscar(ada.jugadorId())).contains(ada);
        assertThat(repository.buscarPorApodo(ada.apodoNormalizado())).contains(ada);
    }

    @Test
    void buscar_inexistente_devuelve_vacio() {
        assertThat(repository.buscar(UUID.randomUUID())).isEmpty();
        assertThat(repository.buscarPorApodo("nadie")).isEmpty();
    }

    @Test
    void guardar_una_cuenta_existente_la_reemplaza() {
        Cuenta ada = cuenta("Ada");
        repository.guardar(ada);
        recargar();

        repository.guardar(ada.conContrasena("otro-hash"));
        recargar();

        assertThat(repository.buscar(ada.jugadorId()).orElseThrow().hashDeContrasena()).isEqualTo("otro-hash");
    }

    @Test
    void dos_cuentas_con_el_mismo_apodo_normalizado_violan_la_unicidad_dentro_de_la_llamada() {
        repository.guardar(cuenta("Ada"));

        assertThatThrownBy(() -> repository.guardar(cuenta("ADA"))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void un_apodo_repetido_llega_como_violacion_de_unicidad_del_indice_del_apodo() {
        // Así reconoce el registro un apodo que otro registro tomó a la vez: por el SQLState y por el nombre que
        // Postgres le dio al índice único, que V3 no nombra.
        repository.guardar(cuenta("Ada"));

        Throwable error = catchThrowable(() -> repository.guardar(cuenta("ADA")));

        assertThat(error).isInstanceOf(DataIntegrityViolationException.class);
        ConstraintViolationException violacion = null;
        for (Throwable causa = error; causa != null && violacion == null; causa = causa.getCause()) {
            if (causa instanceof ConstraintViolationException deHibernate) {
                violacion = deHibernate;
            }
        }
        assertThat(violacion).as("la violación de Hibernate entre las causas").isNotNull();
        assertThat(violacion.getSQLState()).isEqualTo("23505");
        assertThat(violacion.getConstraintName()).isEqualTo("cuenta_apodo_normalizado_key");
    }

    @Test
    void buscar_por_fragmento_filtra_por_apodo_normalizado_y_ordena() {
        repository.guardar(cuenta("Zeta"));
        repository.guardar(cuenta("Ada"));
        repository.guardar(cuenta("Adan"));
        repository.guardar(cuenta("Bea"));

        List<Cuenta> con_ad = repository.buscarPorFragmento("ad", 0, 10);

        assertThat(con_ad).extracting(Cuenta::apodo).containsExactly("Ada", "Adan");
        assertThat(repository.buscarPorFragmento("", 0, 10)).extracting(Cuenta::apodo)
                .containsExactly("Ada", "Adan", "Bea", "Zeta");
    }

    @Test
    void los_comodines_del_fragmento_se_toman_literalmente() {
        repository.guardar(cuenta("Ada"));
        repository.guardar(cuenta("a_b"));
        repository.guardar(cuenta("100%"));
        repository.guardar(cuenta("x\\y"));

        assertThat(repository.buscarPorFragmento("_", 0, 10)).extracting(Cuenta::apodo).containsExactly("a_b");
        assertThat(repository.buscarPorFragmento("%", 0, 10)).extracting(Cuenta::apodo).containsExactly("100%");
        assertThat(repository.buscarPorFragmento("\\", 0, 10)).extracting(Cuenta::apodo).containsExactly("x\\y");
    }

    @Test
    void desde_es_un_desplazamiento_de_filas_y_no_un_numero_de_pagina() {
        for (int i = 0; i < 25; i++) {
            repository.guardar(cuenta("jugador%02d".formatted(i)));
        }

        List<Cuenta> ultimas = repository.buscarPorFragmento("", 20, 21);

        assertThat(ultimas).extracting(Cuenta::apodo)
                .containsExactly("jugador20", "jugador21", "jugador22", "jugador23", "jugador24");
        assertThat(repository.buscarPorFragmento("", 0, 21)).hasSize(21);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void exige_una_transaccion_abierta() {
        assertThatThrownBy(() -> repository.buscar(UUID.randomUUID()))
                .isInstanceOf(IllegalTransactionStateException.class);
        assertThatThrownBy(() -> repository.guardar(cuenta("Ada")))
                .isInstanceOf(IllegalTransactionStateException.class);
    }
}
