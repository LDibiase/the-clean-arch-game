package com.cleanarchgame.adapters.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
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
                "{\"error\":\"cuerpo_demasiado_grande\",\"mensaje\":\"El cuerpo de la petición es demasiado grande\"}");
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

    @Test
    void un_pedido_sin_content_length_ni_transfer_encoding_no_tiene_cuerpo_y_pasa_sin_leer_ni_envolver()
            throws Exception {
        MockHttpServletRequest pedido = new MockHttpServletRequest("GET", "/api/partida") {
            @Override
            public ServletInputStream getInputStream() {
                throw new AssertionError("no tiene cuerpo: no hay nada que leer");
            }
        };
        MockFilterChain cadena = new MockFilterChain();

        filter.doFilter(pedido, new MockHttpServletResponse(), cadena);

        assertThat(cadena.getRequest()).isSameAs(pedido);
    }

    @Test
    void si_leer_los_chunks_falla_es_400_con_la_forma_de_los_errores_y_no_sigue() throws Exception {
        MockFilterChain cadena = new MockFilterChain();
        MockHttpServletResponse respuesta = new MockHttpServletResponse();

        filter.doFilter(conLecturaQueFalla(new IOException("Invalid chunk header")), respuesta, cadena);

        assertThat(cadena.getRequest()).isNull();
        assertThat(respuesta.getStatus()).isEqualTo(400);
        assertThat(respuesta.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(
                "{\"error\":\"datos_invalidos\",\"mensaje\":\"El cuerpo de la petición no se pudo leer\"}");
    }

    @Test
    void si_el_cliente_corto_la_conexion_no_responde_nada_ni_sigue() throws Exception {
        MockFilterChain cadena = new MockFilterChain();
        MockHttpServletResponse respuesta = new MockHttpServletResponse();

        filter.doFilter(conLecturaQueFalla(new EOFException()), respuesta, cadena);

        assertThat(cadena.getRequest()).isNull();
        assertThat(respuesta.getContentLength()).isZero();
        assertThat(respuesta.isCommitted()).isFalse();
    }

    /** Un pedido que llega en chunks: el servidor no sabe el largo hasta terminar de leerlo. */
    private static MockHttpServletRequest sinLargo(String cuerpo) {
        MockHttpServletRequest pedido = enChunks();
        pedido.setCharacterEncoding("UTF-8");
        pedido.setContent(cuerpo.getBytes(StandardCharsets.UTF_8));
        return pedido;
    }

    private static MockHttpServletRequest enChunks() {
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
        pedido.addHeader("Transfer-Encoding", "chunked");
        return pedido;
    }

    /** Un pedido en chunks cuya lectura falla, como cuando un chunk está mal formado o el cliente se va. */
    private static MockHttpServletRequest conLecturaQueFalla(IOException falla) {
        MockHttpServletRequest pedido = new MockHttpServletRequest("POST", "/api/jugadores") {
            @Override
            public long getContentLengthLong() {
                return -1;
            }

            @Override
            public ServletInputStream getInputStream() {
                return new ServletInputStream() {
                    @Override
                    public int read() throws IOException {
                        throw falla;
                    }

                    @Override
                    public boolean isFinished() {
                        return false;
                    }

                    @Override
                    public boolean isReady() {
                        return true;
                    }

                    @Override
                    public void setReadListener(ReadListener listener) {
                        throw new UnsupportedOperationException();
                    }
                };
            }
        };
        pedido.addHeader("Transfer-Encoding", "chunked");
        return pedido;
    }
}
