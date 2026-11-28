package com.cleanarchgame.adapters.web;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.DisconnectedClientHelper;

/**
 * Rechaza con 413 todo pedido cuyo cuerpo pase el tope ({@code juego.pedidos.cuerpo-maximo}): los cuerpos legítimos de
 * la API son JSON de pocos bytes, y uno enorme solo sirve para gastar memoria y CPU leyéndolo.
 *
 * <p>Si el pedido declara su largo ({@code Content-Length}), se decide sin leer nada: Tomcat nunca entrega más bytes
 * que los declarados. Si llega en chunks ({@code Transfer-Encoding}), se lee hasta un byte más que el tope: si llega a
 * leerlo, es 413; si no, el cuerpo ya leído sigue viaje en memoria y el resto de la aplicación lo lee como siempre. Sin
 * ninguno de los dos, el pedido no tiene cuerpo y pasa tal cual.
 *
 * <p>Si leer los chunks falla porque vienen mal formados, es 400. Tomcat ya marcó el error al fallar la lectura y
 * redirige el pedido a su página de error, donde este filter vuelve a pasar y escribe el error con la forma de la API;
 * los headers de CORS y de seguridad, escritos antes de leer, siguen en la respuesta. Si el cliente cortó la conexión,
 * no hay a quién responderle.
 */
public class LimiteDeCuerpoFilter extends OncePerRequestFilter {

    private static final String CODIGO = "cuerpo_demasiado_grande";
    private static final String MENSAJE = "El cuerpo de la petición es demasiado grande";
    private static final String MENSAJE_ILEGIBLE = "El cuerpo de la petición no se pudo leer";

    /** Marca, para la página de error de Tomcat, que el cuerpo de este pedido no se pudo leer. */
    private static final String CUERPO_ILEGIBLE = LimiteDeCuerpoFilter.class.getName() + ".CUERPO_ILEGIBLE";

    private final long tope;
    private final RespuestaDeError respuestaDeError;

    public LimiteDeCuerpoFilter(long tope, RespuestaDeError respuestaDeError) {
        if (tope < 1 || tope >= Integer.MAX_VALUE) {
            throw new IllegalArgumentException("El tope del cuerpo tiene que estar entre 1 byte y 2 GB");
        }
        this.tope = tope;
        this.respuestaDeError = respuestaDeError;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        if (pedido.getDispatcherType() == DispatcherType.ERROR) {
            if (pedido.getAttribute(CUERPO_ILEGIBLE) != null) {
                responderIlegible(respuesta);
            } else {
                cadena.doFilter(pedido, respuesta);
            }
            return;
        }
        long declarado = pedido.getContentLengthLong();
        if (declarado > tope) {
            respuestaDeError.escribir(respuesta, HttpStatus.CONTENT_TOO_LARGE.value(), CODIGO, MENSAJE);
        } else if (declarado >= 0 || pedido.getHeader(HttpHeaders.TRANSFER_ENCODING) == null) {
            cadena.doFilter(pedido, respuesta);
        } else {
            leerEnChunks(pedido, respuesta, cadena);
        }
    }

    private void leerEnChunks(HttpServletRequest pedido, HttpServletResponse respuesta, FilterChain cadena)
            throws ServletException, IOException {
        byte[] cuerpo;
        try {
            cuerpo = pedido.getInputStream().readNBytes((int) tope + 1);
        } catch (IOException e) {
            if (!DisconnectedClientHelper.isClientDisconnectedException(e)) {
                pedido.setAttribute(CUERPO_ILEGIBLE, Boolean.TRUE);
                responderIlegible(respuesta);
            }
            return;
        }
        if (cuerpo.length > tope) {
            respuestaDeError.escribir(respuesta, HttpStatus.CONTENT_TOO_LARGE.value(), CODIGO, MENSAJE);
        } else {
            cadena.doFilter(new ConCuerpoLeido(pedido, cuerpo), respuesta);
        }
    }

    private void responderIlegible(HttpServletResponse respuesta) throws IOException {
        respuestaDeError.escribir(respuesta, HttpStatus.BAD_REQUEST.value(), "datos_invalidos", MENSAJE_ILEGIBLE);
    }

    /** Pasa también por la página de error de Tomcat: ver {@link #leerEnChunks}. */
    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }

    /** El pedido original con el cuerpo ya leído, que se vuelve a entregar desde memoria. */
    private static final class ConCuerpoLeido extends HttpServletRequestWrapper {

        private final byte[] cuerpo;

        ConCuerpoLeido(HttpServletRequest pedido, byte[] cuerpo) {
            super(pedido);
            this.cuerpo = cuerpo;
        }

        @Override
        public ServletInputStream getInputStream() {
            return new CuerpoEnMemoria(cuerpo);
        }

        @Override
        public BufferedReader getReader() throws UnsupportedEncodingException {
            String codificacion = getCharacterEncoding();
            Charset charset;
            try {
                charset = codificacion == null ? StandardCharsets.UTF_8 : Charset.forName(codificacion);
            } catch (IllegalArgumentException e) {
                throw new UnsupportedEncodingException(codificacion);
            }
            return new BufferedReader(new InputStreamReader(new ByteArrayInputStream(cuerpo), charset));
        }
    }

    private static final class CuerpoEnMemoria extends ServletInputStream {

        private final ByteArrayInputStream bytes;

        CuerpoEnMemoria(byte[] cuerpo) {
            this.bytes = new ByteArrayInputStream(cuerpo);
        }

        @Override
        public int read() {
            return bytes.read();
        }

        @Override
        public int read(byte[] destino, int desde, int cuantos) {
            return bytes.read(destino, desde, cuantos);
        }

        @Override
        public int available() {
            return bytes.available();
        }

        @Override
        public boolean isFinished() {
            return bytes.available() == 0;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        /** La API es bloqueante: nunca se lee en modo asincrónico. */
        @Override
        public void setReadListener(ReadListener listener) {
            throw new IllegalStateException("El cuerpo ya está en memoria y no se lee en modo asincrónico");
        }
    }
}
