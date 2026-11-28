package com.cleanarchgame.adapters.web;

import static org.assertj.core.api.Assertions.assertThat;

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

    private static LimiteDePedidosProperties propiedades(boolean habilitado) {
        LimiteDePedidosProperties.Balde balde = new LimiteDePedidosProperties.Balde(1, 1, Duration.ofMinutes(1));
        return new LimiteDePedidosProperties(habilitado, "", 100, balde, balde, balde);
    }

    private static RespuestaDeError respuestaDeError() {
        return new RespuestaDeError(JsonMapper.builder().build());
    }
}
