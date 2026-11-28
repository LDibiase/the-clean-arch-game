package com.cleanarchgame.adapters.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

class IpDelClienteTest {

    private static final String PROXY = "100.64.0.9";

    // ---------------------------------------------------------------- de dónde sale la IP

    @Test
    void sin_header_configurado_es_la_direccion_de_la_conexion_aunque_el_cliente_mande_uno() {
        IpDelCliente ip = new IpDelCliente("");
        MockHttpServletRequest pedido = pedidoDesde("198.51.100.4");
        pedido.addHeader("X-Real-IP", "203.0.113.50");
        pedido.addHeader("X-Forwarded-For", "203.0.113.51");

        assertThat(ip.de(pedido)).isEqualTo("198.51.100.4");
        assertThat(new IpDelCliente(null).de(pedido)).isEqualTo("198.51.100.4");
    }

    @Test
    void con_header_configurado_es_la_que_puso_el_proxy() {
        IpDelCliente ip = new IpDelCliente("X-Real-IP");
        MockHttpServletRequest pedido = pedidoDesde(PROXY);
        pedido.addHeader("x-real-ip", " 203.0.113.50 ");

        assertThat(ip.de(pedido)).isEqualTo("203.0.113.50");
    }

    @Test
    void si_el_header_trae_una_lista_vale_el_ultimo_valor_y_no_el_que_puede_anteponer_el_cliente() {
        IpDelCliente ip = new IpDelCliente("X-Forwarded-For");
        MockHttpServletRequest pedido = pedidoDesde(PROXY);
        pedido.addHeader("X-Forwarded-For", "1.1.1.1, 203.0.113.50");

        assertThat(ip.de(pedido)).isEqualTo("203.0.113.50");
    }

    @Test
    void si_el_header_viene_repetido_vale_el_ultimo() {
        IpDelCliente ip = new IpDelCliente("X-Real-IP");
        MockHttpServletRequest pedido = pedidoDesde(PROXY);
        pedido.addHeader("X-Real-IP", "1.1.1.1");
        pedido.addHeader("X-Real-IP", "203.0.113.50");

        assertThat(ip.de(pedido)).isEqualTo("203.0.113.50");
    }

    @Test
    void si_falta_el_header_configurado_es_la_direccion_de_la_conexion() {
        IpDelCliente ip = new IpDelCliente("X-Real-IP");

        assertThat(ip.de(pedidoDesde(PROXY))).isEqualTo(PROXY);
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "   ", "unknown", "no-soy-una-ip", "999.1.1.1", "1.2.3", "1.2.3.4.5", "1:2:3",
            "203.0.113.50, ", "::1::2", "12345::1", "g::1" })
    void si_el_header_no_trae_una_ip_valida_es_la_direccion_de_la_conexion(String valor) {
        IpDelCliente ip = new IpDelCliente("X-Real-IP");
        MockHttpServletRequest pedido = pedidoDesde(PROXY);
        pedido.addHeader("X-Real-IP", valor);

        assertThat(ip.de(pedido)).isEqualTo(PROXY);
    }

    @Test
    void un_valor_enorme_no_se_usa_como_clave() {
        IpDelCliente ip = new IpDelCliente("X-Real-IP");
        MockHttpServletRequest pedido = pedidoDesde(PROXY);
        pedido.addHeader("X-Real-IP", "1".repeat(5_000));

        assertThat(ip.de(pedido)).isEqualTo(PROXY);
    }

    // ---------------------------------------------------------------- cómo se escribe la clave

    @Test
    void una_ipv4_queda_tal_cual() {
        assertThat(IpDelCliente.normalizar("203.0.113.50")).contains("203.0.113.50");
        assertThat(IpDelCliente.normalizar("0.0.0.0")).contains("0.0.0.0");
        assertThat(IpDelCliente.normalizar("255.255.255.255")).contains("255.255.255.255");
    }

    @Test
    void una_ipv6_se_agrupa_por_su_64_que_es_lo_que_suele_tener_un_solo_cliente() {
        String una = IpDelCliente.normalizar("2001:db8:85a3:8d3:1319:8a2e:370:7348").orElseThrow();
        String misma64 = IpDelCliente.normalizar("2001:db8:85a3:8d3::1").orElseThrow();
        String otra64 = IpDelCliente.normalizar("2001:db8:85a3:8d4::1").orElseThrow();

        assertThat(una).isEqualTo("2001:db8:85a3:8d3::/64");
        assertThat(misma64).isEqualTo(una);
        assertThat(otra64).isNotEqualTo(una);
    }

    @Test
    void las_formas_de_escribir_la_misma_ipv6_dan_la_misma_clave() {
        assertThat(IpDelCliente.normalizar("2001:0DB8:0000:0001:0000:0000:0000:0001"))
                .contains("2001:db8:0:1::/64");
        assertThat(IpDelCliente.normalizar("[2001:db8:0:1::1]")).contains("2001:db8:0:1::/64");
        assertThat(IpDelCliente.normalizar("2001:db8:0:1::1%eth0")).contains("2001:db8:0:1::/64");
        assertThat(IpDelCliente.normalizar("::1")).contains("0:0:0:0::/64");
        assertThat(IpDelCliente.normalizar("0:0:0:0:0:0:0:1")).contains("0:0:0:0::/64");
        assertThat(IpDelCliente.normalizar("::")).contains("0:0:0:0::/64");
        assertThat(IpDelCliente.normalizar("2001:db8::")).contains("2001:db8:0:0::/64");
        assertThat(IpDelCliente.normalizar("64:ff9b::192.0.2.33")).contains("64:ff9b:0:0::/64");
    }

    @Test
    void una_ipv4_escrita_como_ipv6_es_la_ipv4() {
        assertThat(IpDelCliente.normalizar("::ffff:203.0.113.50")).contains("203.0.113.50");
        assertThat(IpDelCliente.normalizar("::ffff:cb00:7132")).contains("203.0.113.50");
        assertThat(IpDelCliente.normalizar("0:0:0:0:0:ffff:203.0.113.50")).contains("203.0.113.50");
    }

    @ParameterizedTest
    @ValueSource(strings = { "", ":", ":::", "1::2::3", "1:2:3:4:5:6:7:8:9", "1:2:3:4:5:6:7", "1:2:3:4:5:6:7::8",
            ":1:2:3:4:5:6:7", "1:2:3:4:5:6:7:", "1.2.3.4::", "::1.2.3", "::1.2.3.256", "fffff::", "::g",
            "1:2:3:4:5:6:1.2.3.4:8", "01.2.3.4x", "-1.2.3.4", "+1.2.3.4", "1..2.3", "localhost", "[::1" })
    void lo_que_no_es_una_ip_no_tiene_clave(String valor) {
        assertThat(IpDelCliente.normalizar(valor)).isEmpty();
    }

    private static MockHttpServletRequest pedidoDesde(String direccion) {
        MockHttpServletRequest pedido = new MockHttpServletRequest("GET", "/api/partida");
        pedido.setRemoteAddr(direccion);
        return pedido;
    }
}
