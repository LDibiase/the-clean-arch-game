package com.cleanarchgame.adapters.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

class LimiteDeCuerpoFilterTest {

    private static final int TOPE = 16;

    private final LimiteDeCuerpoFilter filter =
            new LimiteDeCuerpoFilter(TOPE, new RespuestaDeError(JsonMapper.builder().build()));

    @Test
    void sin_content_length_y_dentro_del_tope_el_cuerpo_llega_entero_por_stream_y_por_reader() throws Exception {
        String json = "{\"apodo\":\"Aña\"}";
        assertThat(json.getBytes(StandardCharsets.UTF_8)).hasSize(TOPE);

        MockFilterChain cadena = new MockFilterChain();
        filter.doFilter(sinLargo(json), new MockHttpServletResponse(), cadena);

        var recibido = cadena.getRequest();
        assertThat(recibido).isNotNull();
        assertThat(new String(recibido.getInputStream().readAllBytes(), StandardCharsets.UTF_8)).isEqualTo(json);

        MockFilterChain otraCadena = new MockFilterChain();
        filter.doFilter(sinLargo(json), new MockHttpServletResponse(), otraCadena);
        try (BufferedReader lector = otraCadena.getRequest().getReader()) {
            assertThat(lector.readLine()).isEqualTo(json);
        }
    }

    @Test
    void sin_content_length_y_un_byte_de_mas_es_413_y_no_sigue() throws Exception {
        MockFilterChain cadena = new MockFilterChain();
        MockHttpServletResponse respuesta = new MockHttpServletResponse();

        filter.doFilter(sinLargo("x".repeat(TOPE + 1)), respuesta, cadena);

        assertThat(cadena.getRequest()).isNull();
        assertThat(respuesta.getStatus()).isEqualTo(413);
        assertThat(respuesta.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(
                "{\"error\":\"cuerpo_demasiado_grande\",\"mensaje\":\"El cuerpo del pedido es demasiado grande\"}");
    }

    @Test
    void con_content_length_de_mas_es_413_sin_leer_nada() throws Exception {
        MockHttpServletRequest pedido = new MockHttpServletRequest("POST", "/api/jugadores");
        pedido.setContent("x".repeat(TOPE + 1).getBytes(StandardCharsets.UTF_8));
        MockFilterChain cadena = new MockFilterChain();
        MockHttpServletResponse respuesta = new MockHttpServletResponse();

        filter.doFilter(pedido, respuesta, cadena);

        assertThat(cadena.getRequest()).isNull();
        assertThat(respuesta.getStatus()).isEqualTo(413);
        assertThat(pedido.getInputStream().available()).isEqualTo(TOPE + 1);
    }

    /** Un pedido que llega en chunks: el servidor no sabe el largo hasta terminar de leerlo. */
    private static MockHttpServletRequest sinLargo(String cuerpo) {
        MockHttpServletRequest pedido = new MockHttpServletRequest("POST", "/api/jugadores") {
            @Override
            public int getContentLength() {
                return -1;
            }

            @Override
            public long getContentLengthLong() {
                return -1;
            }
        };
        pedido.setCharacterEncoding("UTF-8");
        pedido.setContent(cuerpo.getBytes(StandardCharsets.UTF_8));
        return pedido;
    }
}
