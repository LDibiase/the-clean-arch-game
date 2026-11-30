package com.cleanarchgame.adapters.web;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.cleanarchgame.adapters.web.LimitadorDePedidosTest.RelojManual;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class LimiteDePedidosFilterTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String IP = "203.0.113.7";
    private static final String OTRA_IP = "203.0.113.8";
    private static final String MENSAJE_GENERAL =
            "Hiciste demasiadas peticiones seguidas. Esperá un momento y volvé a intentar.";
    private static final String MENSAJE_REGISTRO_POR_IP =
            "Se registraron demasiados jugadores desde tu conexión. Probá de nuevo más tarde.";
    private static final String MENSAJE_REGISTRO_GLOBAL =
            "Se registraron demasiados jugadores nuevos en poco tiempo. Probá de nuevo más tarde.";
    private static final String MENSAJE_LOGIN =
            "Demasiados intentos de entrar desde tu conexión. Probá de nuevo más tarde.";

    private static final int RAFAGA_DE_LOGIN = 3;

    private final RelojManual reloj = new RelojManual();
    private final ListAppender<ILoggingEvent> log = new ListAppender<>();

    private LimitadorDePedidos general;
    private LimitadorDePedidos registroPorIp;
    private LimitadorDePedidos registroGlobal;
    private LimitadorDePedidos login;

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

    // ---------------------------------------------------------------- preflight

    @Test
    void una_preflight_de_cors_que_llegue_hasta_aca_pasa_sin_gastar_ningun_balde() throws Exception {
        LimiteDePedidosFilter filter = filter(1, 1, 1);

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest preflight = pedido("OPTIONS", "/api/jugadores", IP);
            preflight.addHeader("Origin", "http://localhost:5173");
            preflight.addHeader("Access-Control-Request-Method", "POST");
            assertThat(pasa(filter, preflight)).isTrue();
        }

        assertThat(pasa(filter, pedido("POST", "/api/jugadores", IP))).isTrue();
        assertThat(pasa(filter, pedido("GET", "/api/partida", IP))).isFalse();
    }

    // ---------------------------------------------------------------- los baldes, en orden

    @Test
    void un_get_gasta_solo_del_general() throws Exception {
        LimiteDePedidosFilter filter = filter(5, 1, 1);

        assertThat(pasa(filter, pedido("GET", "/api/partida", IP))).isTrue();

        assertThat(disponibles(general, IP)).isEqualTo(4);
        assertThat(disponibles(registroPorIp, IP)).isEqualTo(1);
        assertThat(disponibles(registroGlobal, LimiteDePedidosFilter.CLAVE_GLOBAL)).isEqualTo(1);
        assertThat(disponibles(login, IP)).isEqualTo(RAFAGA_DE_LOGIN);
    }

    @Test
    void un_registro_gasta_de_los_tres_de_registro() throws Exception {
        LimiteDePedidosFilter filter = filter(5, 3, 10);

        assertThat(pasa(filter, pedido("POST", "/api/jugadores", IP))).isTrue();

        assertThat(disponibles(general, IP)).isEqualTo(4);
        assertThat(disponibles(registroPorIp, IP)).isEqualTo(2);
        assertThat(disponibles(registroGlobal, LimiteDePedidosFilter.CLAVE_GLOBAL)).isEqualTo(9);
        assertThat(disponibles(login, IP)).isEqualTo(RAFAGA_DE_LOGIN);
    }

    @Test
    void entrar_gasta_del_general_y_del_de_login() throws Exception {
        LimiteDePedidosFilter filter = filter(5, 3, 10);

        assertThat(pasa(filter, pedido("POST", "/api/sesiones", IP))).isTrue();

        assertThat(disponibles(general, IP)).isEqualTo(4);
        assertThat(disponibles(login, IP)).isEqualTo(RAFAGA_DE_LOGIN - 1);
        assertThat(disponibles(registroPorIp, IP)).isEqualTo(3);
        assertThat(disponibles(registroGlobal, LimiteDePedidosFilter.CLAVE_GLOBAL)).isEqualTo(10);
    }

    @Test
    void si_el_de_login_no_alcanza_es_429_con_su_mensaje_y_no_gasta_del_general() throws Exception {
        LimiteDePedidosFilter filter = filter(10, 1, 1);
        for (int i = 0; i < RAFAGA_DE_LOGIN; i++) {
            assertThat(pasa(filter, pedido("POST", "/api/sesiones", IP))).isTrue();
        }

        MockHttpServletResponse respuesta = filtrar(filter, pedido("POST", "/api/sesiones", IP));

        assert429(respuesta, MENSAJE_LOGIN, 900);
        assertThat(disponibles(general, IP)).isEqualTo(10 - RAFAGA_DE_LOGIN);
        // Desde otra IP se sigue pudiendo entrar.
        assertThat(pasa(filter, pedido("POST", "/api/sesiones", OTRA_IP))).isTrue();
    }

    @Test
    void salir_gasta_solo_del_general() throws Exception {
        LimiteDePedidosFilter filter = filter(5, 1, 1);

        assertThat(pasa(filter, pedido("DELETE", "/api/sesiones/actual", IP))).isTrue();

        assertThat(disponibles(general, IP)).isEqualTo(4);
        assertThat(disponibles(login, IP)).isEqualTo(RAFAGA_DE_LOGIN);
    }

    @Test
    void si_el_general_no_alcanza_es_429_con_su_mensaje_y_no_gasta_de_los_de_registro() throws Exception {
        LimiteDePedidosFilter filter = filter(1, 3, 10);
        pasa(filter, pedido("GET", "/api/partida", IP));

        MockHttpServletResponse respuesta = filtrar(filter, pedido("POST", "/api/jugadores", IP));

        assert429(respuesta, MENSAJE_GENERAL, 60);
        assertThat(disponibles(registroPorIp, IP)).isEqualTo(3);
        assertThat(disponibles(registroGlobal, LimiteDePedidosFilter.CLAVE_GLOBAL)).isEqualTo(10);
    }

    @Test
    void si_el_de_registro_por_ip_no_alcanza_es_429_con_su_mensaje_y_no_gasta_del_general_ni_del_global()
            throws Exception {
        LimiteDePedidosFilter filter = filter(5, 1, 10);
        pasa(filter, pedido("POST", "/api/jugadores", IP));

        MockHttpServletResponse respuesta = filtrar(filter, pedido("POST", "/api/jugadores", IP));

        assert429(respuesta, MENSAJE_REGISTRO_POR_IP, 3600);
        assertThat(disponibles(general, IP)).isEqualTo(4);
        assertThat(disponibles(registroGlobal, LimiteDePedidosFilter.CLAVE_GLOBAL)).isEqualTo(9);
    }

    @Test
    void si_el_global_no_alcanza_es_429_con_su_mensaje_y_no_gasta_del_general_ni_del_de_registro_por_ip()
            throws Exception {
        LimiteDePedidosFilter filter = filter(5, 3, 1);
        pasa(filter, pedido("POST", "/api/jugadores", OTRA_IP));

        MockHttpServletResponse respuesta = filtrar(filter, pedido("POST", "/api/jugadores", IP));

        assert429(respuesta, MENSAJE_REGISTRO_GLOBAL, 3600);
        assertThat(disponibles(general, IP)).isEqualTo(5);
        assertThat(disponibles(registroPorIp, IP)).isEqualTo(3);
    }

    @Test
    void el_global_lo_comparten_todas_las_ips() throws Exception {
        LimiteDePedidosFilter filter = filter(5, 3, 2);

        assertThat(pasa(filter, pedido("POST", "/api/jugadores", "198.51.100.1"))).isTrue();
        assertThat(pasa(filter, pedido("POST", "/api/jugadores", "198.51.100.2"))).isTrue();
        assertThat(pasa(filter, pedido("POST", "/api/jugadores", "198.51.100.3"))).isFalse();
        // El resto de la API sigue andando.
        assertThat(pasa(filter, pedido("GET", "/api/partida", "198.51.100.3"))).isTrue();
    }

    // ---------------------------------------------------------------- log acotado

    @Test
    void los_429_se_loguean_como_mucho_uno_por_minuto_y_el_siguiente_cuenta_los_que_no_se_loguearon()
            throws Exception {
        LimiteDePedidosFilter filter = filter(1, 1, 5);
        pasa(filter, pedido("POST", "/api/jugadores", IP));

        for (int i = 0; i < 100; i++) {
            filtrar(filter, pedido("GET", "/api/partida", IP));
        }
        assertThat(log.list).hasSize(1);
        reloj.avanzar(Duration.ofSeconds(59));
        assertThat(pasa(filter, pedido("GET", "/api/partida", OTRA_IP))).isTrue();
        assertThat(pasa(filter, pedido("GET", "/api/partida", OTRA_IP))).isFalse();
        assertThat(log.list).hasSize(1);
        // A los 60 s el general ya recargó un token, pero el de registro por IP (1 por hora) todavía no.
        reloj.avanzar(Duration.ofSeconds(1));
        assertThat(pasa(filter, pedido("POST", "/api/jugadores", IP))).isFalse();

        assertThat(log.list).hasSize(2);
        ILoggingEvent primero = log.list.get(0);
        assertThat(primero.getLevel()).isEqualTo(Level.WARN);
        assertThat(primero.getFormattedMessage()).contains(IP, "balde general").doesNotContain("sin loguear");
        // Los 99 que siguieron al primero, más el de la otra IP.
        assertThat(log.list.get(1).getFormattedMessage())
                .contains(IP, "balde de registro por IP", "100 rechazos más sin loguear");
    }

    @Test
    void el_log_no_lleva_nada_del_pedido_mas_que_la_ip_agrupada() throws Exception {
        LimiteDePedidosFilter filter = filter(1, 1, 1);
        MockHttpServletRequest primero = pedido("GET", "/api/partida", "2001:db8:1:2:aaaa::1");
        pasa(filter, primero);
        MockHttpServletRequest segundo = pedido("GET", "/api/partida", "2001:db8:1:2:bbbb::1");
        segundo.addHeader("Authorization", "Bearer token-3f2b8c1e");

        filtrar(filter, segundo);

        assertThat(log.list).singleElement().extracting(ILoggingEvent::getFormattedMessage).asString()
                .contains("2001:db8:1:2::/64").doesNotContain("bbbb", "token-3f2b8c1e");
    }

    // ---------------------------------------------------------------- ayudas

    private LimiteDePedidosFilter filter(int rafagaGeneral, int rafagaRegistroPorIp, int rafagaRegistroGlobal) {
        general = new LimitadorDePedidos(rafagaGeneral, 1, Duration.ofMinutes(1), 100, reloj);
        registroPorIp = new LimitadorDePedidos(rafagaRegistroPorIp, 1, Duration.ofHours(1), 100, reloj);
        registroGlobal = new LimitadorDePedidos(rafagaRegistroGlobal, 1, Duration.ofHours(1), 1, reloj);
        login = new LimitadorDePedidos(RAFAGA_DE_LOGIN, 1, Duration.ofMinutes(15), 100, reloj);
        return new LimiteDePedidosFilter(general, registroPorIp, registroGlobal, login, new IpDelCliente(""),
                new RespuestaDeError(JSON), reloj);
    }

    private static MockHttpServletRequest pedido(String metodo, String ruta, String ip) {
        MockHttpServletRequest pedido = new MockHttpServletRequest(metodo, ruta);
        pedido.setServletPath(ruta);
        pedido.setRemoteAddr(ip);
        return pedido;
    }

    private static MockHttpServletResponse filtrar(LimiteDePedidosFilter filter, MockHttpServletRequest pedido)
            throws Exception {
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        filter.doFilter(pedido, respuesta, new MockFilterChain());
        return respuesta;
    }

    /** Si el pedido siguió la cadena. */
    private static boolean pasa(LimiteDePedidosFilter filter, MockHttpServletRequest pedido) throws Exception {
        MockFilterChain cadena = new MockFilterChain();
        filter.doFilter(pedido, new MockHttpServletResponse(), cadena);
        return cadena.getRequest() != null;
    }

    /** Cuántos tokens le quedan a {@code clave}; los gasta para contarlos. */
    private static int disponibles(LimitadorDePedidos limitador, String clave) {
        int cuantos = 0;
        while (limitador.consumir(clave).permitido()) {
            cuantos++;
        }
        return cuantos;
    }

    private static void assert429(MockHttpServletResponse respuesta, String mensaje, long segundos)
            throws Exception {
        assertThat(respuesta.getStatus()).isEqualTo(429);
        assertThat(respuesta.getHeader("Retry-After")).isEqualTo(Long.toString(segundos));
        JsonNode cuerpo = JSON.readTree(respuesta.getContentAsString(StandardCharsets.UTF_8));
        assertThat(cuerpo.propertyNames()).containsExactlyInAnyOrder("error", "mensaje");
        assertThat(cuerpo.get("error").asText()).isEqualTo("demasiados_pedidos");
        assertThat(cuerpo.get("mensaje").asText()).isEqualTo(mensaje);
    }

    private static Logger logger() {
        return (Logger) LoggerFactory.getLogger(LimiteDePedidosFilter.class);
    }
}
