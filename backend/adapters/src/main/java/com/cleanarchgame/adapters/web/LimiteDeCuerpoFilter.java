package com.cleanarchgame.adapters.web;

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
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Rechaza con 413 todo pedido cuyo cuerpo pase el tope ({@code juego.pedidos.cuerpo-maximo}): los cuerpos legítimos de
 * la API son JSON de pocos bytes, y uno enorme solo sirve para gastar memoria y CPU leyéndolo.
 *
 * <p>Si el pedido declara su largo ({@code Content-Length}), se decide sin leer nada: Tomcat nunca entrega más bytes
 * que los declarados. Si no lo declara (llega en chunks), se lee hasta un byte más que el tope: si llega a leerlo, es
 * 413; si no, el cuerpo ya leído sigue viaje en memoria y el resto de la aplicación lo lee como siempre.
 */
public class LimiteDeCuerpoFilter extends OncePerRequestFilter {

    private static final String CODIGO = "cuerpo_demasiado_grande";
    private static final String MENSAJE = "El cuerpo del pedido es demasiado grande";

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
        long declarado = pedido.getContentLengthLong();
        if (declarado > tope) {
            rechazar(respuesta);
        } else if (declarado >= 0) {
            cadena.doFilter(pedido, respuesta);
        } else {
            byte[] cuerpo = pedido.getInputStream().readNBytes((int) tope + 1);
            if (cuerpo.length > tope) {
                rechazar(respuesta);
            } else {
                cadena.doFilter(new ConCuerpoLeido(pedido, cuerpo), respuesta);
            }
        }
    }

    private void rechazar(HttpServletResponse respuesta) throws IOException {
        respuestaDeError.escribir(respuesta, HttpStatus.CONTENT_TOO_LARGE.value(), CODIGO, MENSAJE);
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
