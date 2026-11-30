package com.cleanarchgame.adapters.web;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.cleanarchgame.application.CredencialesDeAdmin;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class AdminPropertiesTest {

    private static final String CLAVE = "una-clave-larga-123";

    private final ListAppender<ILoggingEvent> log = new ListAppender<>();

    @BeforeEach
    void capturarLog() {
        log.start();
        logger().addAppender(log);
        logger().setAdditive(false);
    }

    @AfterEach
    void liberarLog() {
        logger().detachAppender(log);
        logger().setAdditive(true);
    }

    @Test
    void con_los_dos_valores_hay_admin_con_el_apodo_normalizado() {
        Optional<CredencialesDeAdmin> admin = new AdminProperties("  Jefa ", CLAVE).credenciales();

        assertThat(admin).isPresent();
        assertThat(admin.get().apodo()).isEqualTo("jefa");
        assertThat(admin.get().esSuContrasena(CLAVE)).isTrue();
        assertThat(log.list).isEmpty();
    }

    @Test
    void sin_ninguno_de_los_dos_no_hay_admin_y_no_es_un_error() {
        assertThat(new AdminProperties("", "").credenciales()).isEmpty();
        assertThat(new AdminProperties(null, null).credenciales()).isEmpty();
        assertThat(new AdminProperties("  ", " ").credenciales()).isEmpty();

        assertThat(log.list).isEmpty();
    }

    @Test
    void si_falta_uno_no_hay_admin_y_avisa_cual() {
        assertThat(new AdminProperties("jefa", "").credenciales()).isEmpty();
        assertAvisoUnico("JUEGO_ADMIN_CONTRASENA");

        log.list.clear();
        assertThat(new AdminProperties(null, CLAVE).credenciales()).isEmpty();
        assertAvisoUnico("JUEGO_ADMIN_APODO");
    }

    @Test
    void una_contrasena_de_menos_de_12_caracteres_no_alcanza() {
        assertThat(new AdminProperties("jefa", "once-letras").credenciales()).isEmpty();
        assertAvisoUnico("12 caracteres");

        log.list.clear();
        assertThat(new AdminProperties("jefa", "doce-letras!").credenciales()).isPresent();
        assertThat(log.list).isEmpty();
    }

    @Test
    void una_contrasena_de_mas_de_64_caracteres_no_vale_y_lo_avisa_sin_mostrarla() {
        // Con más de 64 el admin no podría entrar nunca: el login rechaza cualquier contraseña tan larga.
        String larga = "clave-larga-".repeat(5) + "abcde";
        assertThat(larga).hasSize(65);

        assertThat(new AdminProperties("jefa", larga).credenciales()).isEmpty();
        assertAvisoUnico("64 caracteres");
        assertThat(log.list.get(0).getFormattedMessage()).doesNotContain(larga, "clave-larga-");

        log.list.clear();
        assertThat(new AdminProperties("jefa", "x".repeat(64)).credenciales()).isPresent();
        assertThat(log.list).isEmpty();
    }

    @Test
    void un_apodo_que_no_seria_valido_para_un_jugador_no_alcanza() {
        assertThat(new AdminProperties("x".repeat(21), CLAVE).credenciales()).isEmpty();

        assertAvisoUnico("JUEGO_ADMIN_APODO", "entre 1 y 20 caracteres");
    }

    @Test
    void ni_los_avisos_ni_toString_muestran_la_contrasena() {
        new AdminProperties("x".repeat(21), "una-clave-secreta-1").credenciales();
        new AdminProperties("", "clave-corta").credenciales();
        new AdminProperties("jefa", "corta").credenciales();

        assertThat(log.list).hasSize(3);
        assertThat(log.list).allSatisfy(e -> assertThat(e.getFormattedMessage())
                .doesNotContain("una-clave-secreta-1", "clave-corta", "corta"));
        assertThat(new AdminProperties("jefa", CLAVE).toString()).contains("jefa").doesNotContain(CLAVE);
    }

    /** Un solo aviso, de nivel WARN, que dice el motivo. */
    private void assertAvisoUnico(String... motivo) {
        assertThat(log.list).singleElement().satisfies(e -> {
            assertThat(e.getLevel()).isEqualTo(Level.WARN);
            assertThat(e.getFormattedMessage()).contains(motivo);
        });
    }

    private static Logger logger() {
        return (Logger) LoggerFactory.getLogger(AdminProperties.class);
    }
}
