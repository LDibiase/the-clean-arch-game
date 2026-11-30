package com.cleanarchgame.adapters.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cleanarchgame.application.CredencialesInvalidasException;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class FiltrosHttpConfigTest {

    private final FiltrosHttpConfig config = new FiltrosHttpConfig();

    @Test
    void el_limite_de_pedidos_se_puede_apagar_y_entonces_ni_se_registra_el_filter() {
        assertThat(config.limiteDePedidos(propiedades(true), Optional.empty(), respuestaDeError()).isEnabled())
                .isTrue();
        assertThat(config.limiteDePedidos(propiedades(false), Optional.empty(), respuestaDeError()).isEnabled())
                .isFalse();
    }

    @Test
    void con_el_limite_apagado_tampoco_hay_limite_por_apodo() {
        LimiteDeLoginPorApodo apagado = config.limiteDeLoginPorApodo(propiedades(false), Optional.empty());
        LimiteDeLoginPorApodo prendido = config.limiteDeLoginPorApodo(propiedades(true), Optional.empty());

        for (int i = 0; i < 5; i++) {
            fallar(apagado);
        }
        // Con el límite prendido, el balde de un intento se agota en el primero.
        fallar(prendido);
        assertThatThrownBy(() -> prendido.intentar("ana", () -> "sesión"))
                .isInstanceOf(LimiteDeLoginPorApodo.DemasiadosIntentosException.class);
    }

    private static void fallar(LimiteDeLoginPorApodo limite) {
        assertThatThrownBy(() -> limite.intentar("ana", () -> {
            throw new CredencialesInvalidasException("Apodo o contraseña incorrectos");
        })).isInstanceOf(CredencialesInvalidasException.class);
    }

    private static LimiteDePedidosProperties propiedades(boolean habilitado) {
        LimiteDePedidosProperties.Balde balde = new LimiteDePedidosProperties.Balde(1, 1, Duration.ofMinutes(1));
        return new LimiteDePedidosProperties(habilitado, "", 100, balde, balde, balde, balde, balde);
    }

    private static RespuestaDeError respuestaDeError() {
        return new RespuestaDeError(JsonMapper.builder().build());
    }
}
