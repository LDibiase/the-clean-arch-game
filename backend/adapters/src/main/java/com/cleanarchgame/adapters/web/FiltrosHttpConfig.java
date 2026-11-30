package com.cleanarchgame.adapters.web;

import jakarta.servlet.DispatcherType;
import java.time.Clock;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.util.unit.DataSize;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Los filters que protegen la API, todos antes de Spring MVC y en este orden:
 *
 * <ol>
 *   <li><b>Headers de seguridad</b>: primero, para que los lleve cualquier respuesta, la corte quien la corte.
 *   <li><b>CORS</b>: responde las preflight sin seguir la cadena (así no gastan ningún balde) y rechaza los orígenes
 *       no configurados; a un pedido permitido le agrega el permiso antes de seguir, así el 429 y el 413 de abajo
 *       llegan con permiso y el front puede leer el error.
 *   <li><b>Límite de pedidos por IP</b> ({@code /api/*}): antes del tope del cuerpo, para que mandar cuerpos enormes
 *       también gaste el balde.
 *   <li><b>Tope del cuerpo</b>.
 * </ol>
 *
 * <p>También arma el límite de intentos fallidos de login por apodo, que no es un filter: solo se sabe si un intento
 * falló después del login, ver {@link LimiteDeLoginPorApodo}.
 */
@Configuration
@EnableConfigurationProperties(LimiteDePedidosProperties.class)
public class FiltrosHttpConfig {

    private static final int ORDEN_HEADERS_DE_SEGURIDAD = Ordered.HIGHEST_PRECEDENCE + 1;
    private static final int ORDEN_CORS = ORDEN_HEADERS_DE_SEGURIDAD + 1;
    private static final int ORDEN_LIMITE_DE_PEDIDOS = ORDEN_CORS + 1;
    private static final int ORDEN_TOPE_DEL_CUERPO = ORDEN_LIMITE_DE_PEDIDOS + 1;

    @Bean
    RespuestaDeError respuestaDeError(JsonMapper json) {
        return new RespuestaDeError(json);
    }

    @Bean
    FilterRegistrationBean<HeadersDeSeguridadFilter> headersDeSeguridad() {
        FilterRegistrationBean<HeadersDeSeguridadFilter> registro =
                new FilterRegistrationBean<>(new HeadersDeSeguridadFilter());
        registro.setOrder(ORDEN_HEADERS_DE_SEGURIDAD);
        registro.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.ERROR);
        return registro;
    }

    @Bean
    FilterRegistrationBean<CorsFilter> cors(CorsConfigurationSource origenesPermitidos) {
        FilterRegistrationBean<CorsFilter> registro = new FilterRegistrationBean<>(new CorsFilter(origenesPermitidos));
        registro.setOrder(ORDEN_CORS);
        return registro;
    }

    @Bean
    FilterRegistrationBean<LimiteDePedidosFilter> limiteDePedidos(LimiteDePedidosProperties limite,
            Optional<Clock> reloj, RespuestaDeError respuestaDeError) {
        Clock relojDelLimite = reloj.orElseGet(Clock::systemUTC);
        LimiteDePedidosFilter filter = new LimiteDePedidosFilter(
                limitador(limite.general(), limite.maximoDeIps(), relojDelLimite),
                limitador(limite.registro(), limite.maximoDeIps(), relojDelLimite),
                limitador(limite.registroGlobal(), 1, relojDelLimite),
                limitador(limite.login(), limite.maximoDeIps(), relojDelLimite),
                new IpDelCliente(limite.headerIp()),
                respuestaDeError,
                relojDelLimite);
        FilterRegistrationBean<LimiteDePedidosFilter> registro = new FilterRegistrationBean<>(filter);
        registro.addUrlPatterns("/api/*");
        registro.setOrder(ORDEN_LIMITE_DE_PEDIDOS);
        registro.setEnabled(limite.habilitado());
        return registro;
    }

    /** Con el límite apagado ({@code juego.limite.habilitado=false}), tampoco limita por apodo. */
    @Bean
    LimiteDeLoginPorApodo limiteDeLoginPorApodo(LimiteDePedidosProperties limite, Optional<Clock> reloj) {
        if (!limite.habilitado()) {
            return LimiteDeLoginPorApodo.sinLimite();
        }
        return new LimiteDeLoginPorApodo(
                limitador(limite.loginPorApodo(), limite.maximoDeIps(), reloj.orElseGet(Clock::systemUTC)));
    }

    @Bean
    FilterRegistrationBean<LimiteDeCuerpoFilter> topeDelCuerpo(
            @Value("${juego.pedidos.cuerpo-maximo}") DataSize cuerpoMaximo, RespuestaDeError respuestaDeError) {
        FilterRegistrationBean<LimiteDeCuerpoFilter> registro =
                new FilterRegistrationBean<>(new LimiteDeCuerpoFilter(cuerpoMaximo.toBytes(), respuestaDeError));
        registro.setOrder(ORDEN_TOPE_DEL_CUERPO);
        // También en la página de error, donde responde por un cuerpo en chunks que no se pudo leer.
        registro.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.ERROR);
        return registro;
    }

    private static LimitadorDePedidos limitador(LimiteDePedidosProperties.Balde balde, int maximoDeIps, Clock reloj) {
        return new LimitadorDePedidos(balde.rafaga(), balde.recarga(), balde.periodo(), maximoDeIps, reloj);
    }
}
