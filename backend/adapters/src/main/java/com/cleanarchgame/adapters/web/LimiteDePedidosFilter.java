package com.cleanarchgame.adapters.web;

import com.cleanarchgame.adapters.web.LimitadorDePedidos.Consumo;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Límite de pedidos para toda la API, con cuatro baldes:
 *
 * <ol>
 *   <li><b>general</b>, por IP, para cualquier pedido;
 *   <li><b>de registro por IP</b>, más estricto, para el registro de jugadores, que es lo único que crea filas sin una
 *       credencial previa;
 *   <li><b>de registro global</b>, una sola clave para todas las IPs: el techo de registros que un límite por IP no
 *       puede poner frente a quien rota miles de IPs;
 *   <li><b>de login</b>, por IP, para los intentos de entrar: frena a quien prueba contraseñas desde una conexión. Los
 *       intentos fallidos contra un mismo apodo desde muchas IPs los frena {@link LimiteDeLoginPorApodo}.
 * </ol>
 *
 * <p>Un registro necesita token en el general y en los dos de registro; entrar, en el general y en el de login;
 * cualquier otro pedido, solo en el general. Se consultan en ese orden y se gasta de todos o de ninguno: un pedido
 * rechazado no le gasta nada a ningún balde, y el 429 dice el primero que no alcanzó, con su {@code Retry-After} y su
 * mensaje.
 *
 * <p>Los 429 se loguean como mucho uno por minuto, con la cuenta de los que no se loguearon desde el anterior: quien
 * insista no puede inundar el log. Del pedido solo va la IP agrupada que es la clave del balde.
 *
 * <p>Las preflight de CORS no gastan ningún balde: las responde antes el filter de CORS, y si alguna llegara hasta acá,
 * pasa sin gastar.
 */
public class LimiteDePedidosFilter extends OncePerRequestFilter {

    /** La única clave del balde de registro global. */
    static final String CLAVE_GLOBAL = "todas";

    private static final Logger LOG = LoggerFactory.getLogger(LimiteDePedidosFilter.class);
    private static final Duration ENTRE_AVISOS = Duration.ofMinutes(1);
    private static final String RUTA_DE_REGISTRO = "/api/jugadores";
    private static final String RUTA_DE_LOGIN = "/api/sesiones";
    private static final String CODIGO = "demasiados_pedidos";
    private static final String MENSAJE_GENERAL =
            "Hiciste demasiadas peticiones seguidas. Esperá un momento y volvé a intentar.";
    private static final String MENSAJE_REGISTRO_POR_IP =
            "Se registraron demasiados jugadores desde tu conexión. Probá de nuevo más tarde.";
    private static final String MENSAJE_REGISTRO_GLOBAL =
            "Se registraron demasiados jugadores nuevos en poco tiempo. Probá de nuevo más tarde.";
    private static final String MENSAJE_LOGIN =
            "Demasiados intentos de entrar desde tu conexión. Probá de nuevo más tarde.";

    /** Un balde que tiene que alcanzar para este pedido: de qué limitador, con qué clave, y qué decir si no alcanza. */
    private record Balde(String nombre, LimitadorDePedidos limitador, String clave, String mensaje) {}

    private record Rechazo(Balde balde, Consumo consumo) {}

    private final LimitadorDePedidos general;
    private final LimitadorDePedidos registroPorIp;
    private final LimitadorDePedidos registroGlobal;
    private final LimitadorDePedidos login;
    private final IpDelCliente ipDelCliente;
    private final RespuestaDeError respuestaDeError;
    private final Clock reloj;

    /** Cuándo se puede loguear el próximo 429, y cuántos se callaron desde el último. Con el lock del filter. */
    private long proximoAviso = Long.MIN_VALUE;
    private long sinLoguear;

    public LimiteDePedidosFilter(LimitadorDePedidos general, LimitadorDePedidos registroPorIp,
            LimitadorDePedidos registroGlobal, LimitadorDePedidos login, IpDelCliente ipDelCliente,
            RespuestaDeError respuestaDeError, Clock reloj) {
        this.general = general;
        this.registroPorIp = registroPorIp;
        this.registroGlobal = registroGlobal;
        this.login = login;
        this.ipDelCliente = ipDelCliente;
        this.respuestaDeError = respuestaDeError;
        this.reloj = reloj;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest pedido) {
        return CorsUtils.isPreFlightRequest(pedido);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        String ip = ipDelCliente.de(pedido);
        Balde deTodos = new Balde("general", general, ip, MENSAJE_GENERAL);
        List<Balde> baldes;
        if (esPost(pedido, RUTA_DE_REGISTRO)) {
            baldes = List.of(deTodos,
                    new Balde("de registro por IP", registroPorIp, ip, MENSAJE_REGISTRO_POR_IP),
                    new Balde("de registro global", registroGlobal, CLAVE_GLOBAL, MENSAJE_REGISTRO_GLOBAL));
        } else if (esPost(pedido, RUTA_DE_LOGIN)) {
            baldes = List.of(deTodos, new Balde("de login", login, ip, MENSAJE_LOGIN));
        } else {
            baldes = List.of(deTodos);
        }
        Rechazo rechazo = gastarDeTodosODeNinguno(baldes, ip);
        if (rechazo == null) {
            cadena.doFilter(pedido, respuesta);
            return;
        }
        respuesta.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(rechazo.consumo().segundosParaReintentar()));
        respuestaDeError.escribir(respuesta, HttpStatus.TOO_MANY_REQUESTS.value(), CODIGO, rechazo.balde().mensaje());
    }

    /**
     * Con el lock del filter tomado nadie más gasta de estos baldes entre la consulta y el gasto: si la consulta dijo
     * que todos alcanzan, alcanzan. Devuelve el primer balde que no alcanzó, o {@code null} si se gastó de todos.
     */
    private synchronized Rechazo gastarDeTodosODeNinguno(List<Balde> baldes, String ip) {
        for (Balde balde : baldes) {
            Consumo consumo = balde.limitador().consultar(balde.clave());
            if (!consumo.permitido()) {
                avisar(ip, balde);
                return new Rechazo(balde, consumo);
            }
        }
        for (Balde balde : baldes) {
            balde.limitador().consumir(balde.clave());
        }
        return null;
    }

    private void avisar(String ip, Balde balde) {
        long ahora = reloj.millis();
        if (ahora < proximoAviso) {
            sinLoguear++;
            return;
        }
        if (sinLoguear == 0) {
            LOG.warn("429 a {} por el balde {}", ip, balde.nombre());
        } else {
            LOG.warn("429 a {} por el balde {}; desde el aviso anterior hubo {} rechazos más sin loguear", ip,
                    balde.nombre(), sinLoguear);
        }
        sinLoguear = 0;
        proximoAviso = ahora + ENTRE_AVISOS.toMillis();
    }

    /**
     * La ruta se mira como la deja Tomcat (decodificada, sin parámetros {@code ;x=y}), que es como la ve Spring MVC
     * para elegir el controller: otra forma de escribirla no saltea los baldes de registro ni el de login.
     */
    private static boolean esPost(HttpServletRequest pedido, String rutaBuscada) {
        String ruta = pedido.getServletPath() + (pedido.getPathInfo() == null ? "" : pedido.getPathInfo());
        return "POST".equals(pedido.getMethod()) && rutaBuscada.equals(ruta);
    }
}
