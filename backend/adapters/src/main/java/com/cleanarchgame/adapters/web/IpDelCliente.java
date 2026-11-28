package com.cleanarchgame.adapters.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * La IP de la que viene un pedido, como clave del límite de pedidos.
 *
 * <p>Detrás de un proxy (el borde de Railway) la conexión llega desde el proxy, y {@code getRemoteAddr()} es la del
 * proxy para todos. La IP real viene en el header que escribe el borde, configurado en
 * {@code juego.limite.header-ip}. Sin header configurado, que es el caso sin proxy (desarrollo local), vale la
 * dirección de la conexión: un header que mandara el cliente sería falsificable, y nunca se mira.
 *
 * <p>Si el header aparece más de una vez o trae una lista (como {@code X-Forwarded-For}), vale el último valor: es el
 * que agregó el proxy más cercano, y lo de la izquierda lo puede anteponer el cliente. Si el header falta o no trae una
 * IP, vale la dirección de la conexión.
 *
 * <p>Una IPv6 se agrupa por su /64, que es lo que suele tener un solo cliente (una casa, un teléfono): si no, cambiar
 * los últimos 64 bits daría un balde nuevo por pedido. Una IPv4 escrita como IPv6 ({@code ::ffff:a.b.c.d}) es la IPv4.
 *
 * <p>Avisa en el log, una sola vez cada cosa, lo que hace pensar que la configuración no coincide con el despliegue:
 * un pedido con {@code X-Real-IP} o {@code X-Forwarded-For} sin header configurado (hay un proxy delante y todos
 * comparten su IP), o un pedido sin el header configurado o sin una IP en él (no hay un proxy que lo escriba). Los
 * avisos no llevan lo que mandó el cliente.
 */
public class IpDelCliente {

    private static final Logger LOG = LoggerFactory.getLogger(IpDelCliente.class);

    /** Una IPv6 escrita del todo, con una IPv4 al final y una zona, ocupa menos que esto. */
    private static final int LARGO_MAXIMO = 64;

    private final String header;
    private final AtomicBoolean avisoSinHeader = new AtomicBoolean();
    private final AtomicBoolean avisoHeaderFaltante = new AtomicBoolean();

    /** @param header el header de confianza con la IP del cliente, o vacío si no hay proxy delante */
    public IpDelCliente(String header) {
        this.header = header == null || header.isBlank() ? null : header.trim();
    }

    public String de(HttpServletRequest pedido) {
        String conexion = pedido.getRemoteAddr();
        String deLaConexion = normalizar(conexion).orElse(conexion);
        if (header == null) {
            if ((pedido.getHeader("X-Real-IP") != null || pedido.getHeader("X-Forwarded-For") != null)
                    && avisoSinHeader.compareAndSet(false, true)) {
                LOG.warn("Llegó un pedido con X-Real-IP o X-Forwarded-For y juego.limite.header-ip está vacío: si hay"
                        + " un proxy delante, todos los pedidos comparten el límite de la IP del proxy. En Railway,"
                        + " definí JUEGO_LIMITE_HEADER_IP=X-Real-IP. Este aviso no se repite.");
            }
            return deLaConexion;
        }
        Optional<String> delProxy = normalizar(ultimoValor(pedido));
        if (delProxy.isPresent()) {
            return delProxy.get();
        }
        if (avisoHeaderFaltante.compareAndSet(false, true)) {
            LOG.warn("Llegó un pedido sin una IP en {} (juego.limite.header-ip): se usa la dirección de la conexión,"
                    + " {}. Si no hay un proxy delante que escriba ese header, dejalo vacío. Este aviso no se repite.",
                    header, deLaConexion);
        }
        return deLaConexion;
    }

    private String ultimoValor(HttpServletRequest pedido) {
        List<String> valores = Collections.list(pedido.getHeaders(header));
        if (valores.isEmpty()) {
            return null;
        }
        String ultimo = valores.getLast();
        return ultimo.substring(ultimo.lastIndexOf(',') + 1);
    }

    /** La clave de una IP escrita como texto, o vacío si el texto no es una IP. */
    static Optional<String> normalizar(String texto) {
        if (texto == null || texto.length() > LARGO_MAXIMO) {
            return Optional.empty();
        }
        String ip = texto.trim();
        if (ip.startsWith("[") && ip.endsWith("]")) {
            ip = ip.substring(1, ip.length() - 1);
        }
        int zona = ip.indexOf('%');
        if (zona >= 0) {
            ip = ip.substring(0, zona);
        }
        if (!ip.contains(":")) {
            return Optional.ofNullable(octetos(ip)).map(IpDelCliente::comoIpv4);
        }
        int[] grupos = gruposIpv6(ip);
        if (grupos == null) {
            return Optional.empty();
        }
        if (esIpv4EscritaComoIpv6(grupos)) {
            int[] ipv4 = { grupos[6] >> 8, grupos[6] & 0xff, grupos[7] >> 8, grupos[7] & 0xff };
            return Optional.of(comoIpv4(ipv4));
        }
        return Optional.of(String.format("%x:%x:%x:%x::/64", grupos[0], grupos[1], grupos[2], grupos[3]));
    }

    private static String comoIpv4(int[] octetos) {
        return octetos[0] + "." + octetos[1] + "." + octetos[2] + "." + octetos[3];
    }

    private static boolean esIpv4EscritaComoIpv6(int[] grupos) {
        for (int i = 0; i < 5; i++) {
            if (grupos[i] != 0) {
                return false;
            }
        }
        return grupos[5] == 0xffff;
    }

    /** Los cuatro octetos de una IPv4 {@code a.b.c.d}, o {@code null} si no lo es. */
    private static int[] octetos(String texto) {
        String[] partes = texto.split("\\.", -1);
        if (partes.length != 4) {
            return null;
        }
        int[] octetos = new int[4];
        for (int i = 0; i < 4; i++) {
            if (!soloDigitos(partes[i], 3)) {
                return null;
            }
            octetos[i] = Integer.parseInt(partes[i]);
            if (octetos[i] > 255) {
                return null;
            }
        }
        return octetos;
    }

    /** Los ocho grupos de 16 bits de una IPv6, o {@code null} si no lo es. */
    private static int[] gruposIpv6(String texto) {
        String[] mitades = texto.split("::", -1);
        if (mitades.length > 2) {
            return null;
        }
        boolean comprimida = mitades.length == 2;
        List<Integer> antes = grupos(mitades[0], !comprimida);
        List<Integer> despues = comprimida ? grupos(mitades[1], true) : List.of();
        if (antes == null || despues == null) {
            return null;
        }
        int ceros = 8 - antes.size() - despues.size();
        if (comprimida ? ceros < 1 : ceros != 0) {
            return null;
        }
        int[] grupos = new int[8];
        for (int i = 0; i < antes.size(); i++) {
            grupos[i] = antes.get(i);
        }
        for (int i = 0; i < despues.size(); i++) {
            grupos[8 - despues.size() + i] = despues.get(i);
        }
        return grupos;
    }

    /**
     * Los grupos separados por {@code :} de un tramo de IPv6; el último puede ser una IPv4, que vale dos grupos, si el
     * tramo es el final de la dirección. {@code null} si algún grupo no es válido.
     */
    private static List<Integer> grupos(String tramo, boolean esElFinal) {
        if (tramo.isEmpty()) {
            return List.of();
        }
        String[] partes = tramo.split(":", -1);
        List<Integer> grupos = new ArrayList<>();
        for (int i = 0; i < partes.length; i++) {
            String parte = partes[i];
            if (esElFinal && i == partes.length - 1 && parte.contains(".")) {
                int[] ipv4 = octetos(parte);
                if (ipv4 == null) {
                    return null;
                }
                grupos.add(ipv4[0] << 8 | ipv4[1]);
                grupos.add(ipv4[2] << 8 | ipv4[3]);
            } else if (soloHexadecimales(parte, 4)) {
                grupos.add(Integer.parseInt(parte, 16));
            } else {
                return null;
            }
        }
        return grupos;
    }

    private static boolean soloDigitos(String texto, int largoMaximo) {
        return !texto.isEmpty() && texto.length() <= largoMaximo && texto.chars().allMatch(c -> c >= '0' && c <= '9');
    }

    private static boolean soloHexadecimales(String texto, int largoMaximo) {
        return !texto.isEmpty() && texto.length() <= largoMaximo
                && texto.chars().allMatch(c -> Character.digit(c, 16) >= 0 && c < 128);
    }
}
