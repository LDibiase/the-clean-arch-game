package com.cleanarchgame.adapters.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.cleanarchgame.adapters.web.LimitadorDePedidosTest.RelojManual;
import com.cleanarchgame.adapters.web.LimiteDeLoginPorApodo.DemasiadosIntentosException;
import com.cleanarchgame.application.CredencialesInvalidasException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class LimiteDeLoginPorApodoTest {

    private static final String SESION = "sesión";

    private final RelojManual reloj = new RelojManual();
    /** Dos intentos fallidos por apodo, y uno más por minuto. */
    private final LimiteDeLoginPorApodo limite =
            new LimiteDeLoginPorApodo(new LimitadorDePedidos(2, 1, Duration.ofMinutes(1), 100, reloj));

    @Test
    void un_login_exitoso_no_gasta() {
        for (int i = 0; i < 5; i++) {
            assertThat(limite.intentar("ana", () -> SESION)).isEqualTo(SESION);
        }

        fallar("ana");
        fallar("ana");
        assertBloqueado("ana");
    }

    @Test
    void el_intento_se_toma_antes_de_probar_la_contrasena_y_los_simultaneos_no_pasan_de_la_rafaga() {
        AtomicInteger probados = new AtomicInteger();

        // Tres logins a la vez: cada uno empieza mientras el anterior todavía está probando la contraseña.
        Throwable tercero = catchThrowable(() -> limite.intentar("ana", () -> {
            probados.incrementAndGet();
            return limite.intentar("ana", () -> {
                probados.incrementAndGet();
                return limite.intentar("ana", () -> {
                    probados.incrementAndGet();
                    return SESION;
                });
            });
        }));

        assertThat(tercero).isInstanceOf(DemasiadosIntentosException.class);
        assertThat(probados).hasValue(2);
        // Los dos que llegaron a probar no fallaron por credenciales: devolvieron su intento.
        fallar("ana");
        fallar("ana");
        assertBloqueado("ana");
    }

    @Test
    void cada_intento_fallido_gasta_y_relanza_el_error_del_login() {
        assertThatThrownBy(() -> limite.intentar("ana", LimiteDeLoginPorApodoTest::credencialesInvalidas))
                .isInstanceOf(CredencialesInvalidasException.class)
                .hasMessage("Apodo o contraseña incorrectos");
        fallar("ana");

        DemasiadosIntentosException bloqueado = assertBloqueado("ana");

        assertThat(bloqueado).hasMessage("Demasiados intentos para ese apodo. Esperá un rato y volvé a probar.");
        assertThat(bloqueado.segundosParaReintentar()).isEqualTo(60);
    }

    @Test
    void bloqueado_ni_siquiera_prueba_la_contrasena() {
        fallar("ana");
        fallar("ana");
        AtomicInteger intentos = new AtomicInteger();

        assertThatThrownBy(() -> limite.intentar("ana", () -> SESION + intentos.incrementAndGet()))
                .isInstanceOf(DemasiadosIntentosException.class);

        assertThat(intentos).hasValue(0);
    }

    @Test
    void pasado_el_retry_after_vuelve_a_dejar_probar() {
        fallar("ana");
        fallar("ana");
        reloj.avanzar(Duration.ofSeconds(assertBloqueado("ana").segundosParaReintentar()));

        assertThat(limite.intentar("ana", () -> SESION)).isEqualTo(SESION);
        fallar("ana");
        assertBloqueado("ana");
    }

    @Test
    void el_apodo_se_compara_normalizado_y_cortado_a_20_caracteres() {
        fallar("  ANA ");
        fallar("ana");
        assertBloqueado("Ana");

        String veinte = "b".repeat(20);
        fallar(veinte + "xxxxx");
        fallar(veinte + "yyyyy");
        assertBloqueado(veinte);
    }

    @Test
    void un_apodo_no_le_gasta_a_otro() {
        fallar("ana");
        fallar("ana");

        assertThat(limite.intentar("beto", () -> SESION)).isEqualTo(SESION);
        fallar("beto");
    }

    @Test
    void un_error_que_no_es_de_credenciales_no_gasta() {
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> limite.intentar("ana", () -> {
                throw new IllegalStateException("se cayó la base");
            })).isInstanceOf(IllegalStateException.class);
        }

        fallar("ana");
    }

    @Test
    void sin_apodo_no_hay_a_quien_limitar() {
        for (int i = 0; i < 5; i++) {
            fallar(null);
        }
    }

    @Test
    void sin_limite_nunca_bloquea() {
        LimiteDeLoginPorApodo sinLimite = LimiteDeLoginPorApodo.sinLimite();

        for (int i = 0; i < 50; i++) {
            assertThatThrownBy(() -> sinLimite.intentar("ana", LimiteDeLoginPorApodoTest::credencialesInvalidas))
                    .isInstanceOf(CredencialesInvalidasException.class);
        }
    }

    /** Un login fallido: tiene que llegar a probar la contraseña, y no ser frenado por el límite. */
    private void fallar(String apodo) {
        assertThatThrownBy(() -> limite.intentar(apodo, LimiteDeLoginPorApodoTest::credencialesInvalidas))
                .isInstanceOf(CredencialesInvalidasException.class);
    }

    private DemasiadosIntentosException assertBloqueado(String apodo) {
        Throwable error = catchThrowable(() -> limite.intentar(apodo, () -> SESION));
        assertThat(error).isInstanceOf(DemasiadosIntentosException.class);
        return (DemasiadosIntentosException) error;
    }

    private static String credencialesInvalidas() {
        throw new CredencialesInvalidasException("Apodo o contraseña incorrectos");
    }
}
