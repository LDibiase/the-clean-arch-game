package com.cleanarchgame.adapters.web;

import com.cleanarchgame.adapters.web.LimitadorDePedidos.Consumo;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Límite de pedidos por IP para toda la API, con dos baldes: uno general para cualquier pedido y uno más estricto para
 * el registro de jugadores, que es lo único que crea filas sin una credencial previa. Un registro gasta de los dos;
 * primero del general, así que si ese ya no alcanza no toca el de registro. Pasado el límite responde 429 con
 * {@code Retry-After}.
 *
 * <p>Las preflight de CORS no gastan ningún balde: las responde antes el filter de CORS, y acá además se dejan pasar.
 */
public class LimiteDePedidosFilter extends OncePerRequestFilter {

    private static final String RUTA_DE_REGISTRO = "/api/jugadores";
    private static final String CODIGO = "demasiados_pedidos";
    private static final String MENSAJE_GENERAL =
            "Hiciste demasiados pedidos seguidos. Esperá un momento y volvé a intentar.";
    private static final String MENSAJE_REGISTRO =
            "Se registraron demasiados jugadores desde tu conexión. Probá de nuevo más tarde.";

    private final LimitadorDePedidos general;
    private final LimitadorDePedidos registro;
    private final IpDelCliente ipDelCliente;
    private final RespuestaDeError respuestaDeError;

    public LimiteDePedidosFilter(LimitadorDePedidos general, LimitadorDePedidos registro, IpDelCliente ipDelCliente,
            RespuestaDeError respuestaDeError) {
        this.general = general;
        this.registro = registro;
        this.ipDelCliente = ipDelCliente;
        this.respuestaDeError = respuestaDeError;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest pedido) {
        return CorsUtils.isPreFlightRequest(pedido);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        String ip = ipDelCliente.de(pedido);
        Consumo consumo = general.consumir(ip);
        if (!consumo.permitido()) {
            rechazar(respuesta, consumo, MENSAJE_GENERAL);
            return;
        }
        if (esRegistro(pedido)) {
            consumo = registro.consumir(ip);
            if (!consumo.permitido()) {
                rechazar(respuesta, consumo, MENSAJE_REGISTRO);
                return;
            }
        }
        cadena.doFilter(pedido, respuesta);
    }

    /**
     * La ruta se mira como la deja Tomcat (decodificada, sin parámetros {@code ;x=y}), que es como la ve Spring MVC
     * para elegir el controller: otra forma de escribirla no saltea el balde.
     */
    private static boolean esRegistro(HttpServletRequest pedido) {
        String ruta = pedido.getServletPath() + (pedido.getPathInfo() == null ? "" : pedido.getPathInfo());
        return "POST".equals(pedido.getMethod()) && RUTA_DE_REGISTRO.equals(ruta);
    }

    private void rechazar(HttpServletResponse respuesta, Consumo consumo, String mensaje) throws IOException {
        respuesta.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(consumo.segundosParaReintentar()));
        respuestaDeError.escribir(respuesta, HttpStatus.TOO_MANY_REQUESTS.value(), CODIGO, mensaje);
    }
}
