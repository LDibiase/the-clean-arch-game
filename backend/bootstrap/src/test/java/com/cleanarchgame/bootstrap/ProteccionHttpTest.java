package com.cleanarchgame.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import com.cleanarchgame.application.port.GeneradorDeTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Las defensas de la API frente a pedidos abusivos, por HTTP real: el tope del cuerpo, el límite de pedidos por IP y
 * los headers de seguridad, y que los tres convivan con CORS. Los baldes son chicos para llegar al límite en pocos
 * pedidos, el reloj de la aplicación (el del límite, y también el de las sesiones) lo mueve el test, y cada test pide
 * desde su propia IP (el header de confianza es {@code X-Real-IP}, como detrás del borde de Railway) para no gastar los
 * baldes de otro. El tope del cuerpo es el de {@code application.yml}. No hay administrador configurado.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "juego.limite.header-ip=X-Real-IP",
        "juego.limite.general.rafaga=5",
        "juego.limite.general.recarga=5",
        "juego.limite.general.periodo=1m",
        "juego.limite.registro.rafaga=2",
        "juego.limite.registro.recarga=2",
        "juego.limite.registro.periodo=1h",
        "juego.limite.registro-global.rafaga=30",
        "juego.limite.registro-global.recarga=30",
        "juego.limite.registro-global.periodo=1h",
        "juego.limite.login.rafaga=2",
        "juego.limite.login.recarga=2",
        "juego.limite.login.periodo=15m",
        // Los 429 se loguean (acotados); acá se provocan a propósito y no ensucian la salida.
        "logging.level.com.cleanarchgame.adapters.web.LimiteDePedidosFilter=ERROR" })
@Import(ProteccionHttpTest.ConRelojManual.class)
@Testcontainers
class ProteccionHttpTest {

    private static final String ORIGEN = "http://localhost:5173";
    private static final int TOPE = 8 * 1024;
    private static final String MENSAJE_GENERAL =
            "Hiciste demasiadas peticiones seguidas. Esperá un momento y volvé a intentar.";
    private static final String MENSAJE_REGISTRO =
            "Se registraron demasiados jugadores desde tu conexión. Probá de nuevo más tarde.";
    private static final String MENSAJE_REGISTRO_GLOBAL =
            "Se registraron demasiados jugadores nuevos en poco tiempo. Probá de nuevo más tarde.";
    private static final String MENSAJE_LOGIN =
            "Demasiados intentos de entrar desde tu conexión. Probá de nuevo más tarde.";
    private static final String CLAVE = "una-clave-segura";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    /** La IP desde la que pide este test; ningún otro test la usa. */
    private final String ip = ipAlAzar();

    @LocalServerPort
    int puerto;

    @Autowired
    RelojManual reloj;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    GeneradorDeTokens tokens;

    @TestConfiguration
    static class ConRelojManual {

        /** Reemplaza al reloj del sistema en toda la aplicación. */
        @Bean
        @Primary
        RelojManual relojManual() {
            return new RelojManual();
        }
    }

    // ---------------------------------------------------------------- tope del cuerpo

    @Test
    void un_cuerpo_que_declara_mas_de_8_KB_es_413_con_la_forma_de_los_errores_y_cors() throws Exception {
        HttpResponse<String> respuesta = enviar(registro(TOPE + 1).header("Origin", ORIGEN));

        assertError(respuesta, 413, "cuerpo_demasiado_grande");
        assertThat(cuerpo(respuesta).get("mensaje").asText()).isEqualTo("El cuerpo de la petición es demasiado grande");
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Origin")).contains(ORIGEN);
        assertHeadersDeSeguridad(respuesta);
    }

    @Test
    void un_cuerpo_de_exactamente_8_KB_se_procesa() throws Exception {
        String apodo = apodoUnico();

        HttpResponse<String> respuesta = enviar(registro(apodo, TOPE));

        assertThat(respuesta.statusCode()).as(respuesta.body()).isEqualTo(200);
        assertThat(cuerpo(respuesta).get("partida").get("apodo").asText()).isEqualTo(apodo);
    }

    @Test
    void un_cuerpo_sin_content_length_que_se_pasa_al_leerlo_es_413() throws Exception {
        HttpResponse<String> respuesta =
                enviar(registroEnChunks(apodoUnico(), TOPE + 1).header("Origin", ORIGEN));

        assertError(respuesta, 413, "cuerpo_demasiado_grande");
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Origin")).contains(ORIGEN);
        assertHeadersDeSeguridad(respuesta);
    }

    @Test
    void un_cuerpo_sin_content_length_dentro_del_tope_llega_entero() throws Exception {
        String apodo = apodoUnico();

        HttpResponse<String> respuesta = enviar(registroEnChunks(apodo, TOPE));

        assertThat(respuesta.statusCode()).as(respuesta.body()).isEqualTo(200);
        assertThat(cuerpo(respuesta).get("partida").get("apodo").asText()).isEqualTo(apodo);
        assertThat(get("/api/partida", token(respuesta)).statusCode()).isEqualTo(200);
    }

    @Test
    void un_cuerpo_enorme_es_413_y_no_llega_a_tocar_la_partida() throws Exception {
        String jugador = registrar();
        String antes = get("/api/partida", jugador).body();

        // 1 MB y no más: pasados los 2 MB (server.tomcat.max-swallow-size), Tomcat corta la conexión sin leer el resto
        // y, según cuándo llegue el corte, el cliente puede no alcanzar a leer el 413.
        String enorme = "{\"ronda\":0,\"hechizoId\":\"" + "a".repeat(1_000_000) + "\"}";
        HttpResponse<String> respuesta = enviar(pedido("/api/combates/actual/hechizos", jugador)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(enorme)));

        assertError(respuesta, 413, "cuerpo_demasiado_grande");
        assertThat(respuesta.body().length()).isLessThan(200);
        assertThat(get("/api/partida", jugador).body()).isEqualTo(antes);
    }

    @Test
    void un_cuerpo_en_chunks_mal_formado_es_400_con_la_forma_de_los_errores_y_cors() throws Exception {
        RespuestaCruda respuesta = enviarCrudo("POST /api/jugadores HTTP/1.1\r\n"
                + "Host: localhost\r\n"
                + "Origin: " + ORIGEN + "\r\n"
                + "X-Real-IP: " + ip + "\r\n"
                + "Content-Type: application/json\r\n"
                + "Transfer-Encoding: chunked\r\n"
                + "Connection: close\r\n"
                + "\r\n"
                + "zz\r\n{}\r\n0\r\n\r\n"); // "zz" no es un largo de chunk en hexadecimal

        assertThat(respuesta.estado()).as(respuesta.toString()).isEqualTo(400);
        assertThat(respuesta.headers().get("Content-Type")).as(respuesta.toString()).startsWith("application/json");
        JsonNode json = JSON.readTree(respuesta.cuerpo());
        assertThat(json.propertyNames()).containsExactlyInAnyOrder("error", "mensaje");
        assertThat(json.get("error").asText()).isEqualTo("datos_invalidos");
        assertThat(json.get("mensaje").asText()).isEqualTo("El cuerpo de la petición no se pudo leer");
        assertThat(respuesta.headers().get("Access-Control-Allow-Origin")).isEqualTo(ORIGEN);
        assertThat(respuesta.headers().get("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @Test
    void un_multipart_mal_formado_es_un_error_del_cliente_y_no_un_500() throws Exception {
        HttpResponse<String> respuesta = enviar(pedido("/api/jugadores", null)
                .header("Content-Type", "multipart/form-data; boundary=limite")
                .POST(HttpRequest.BodyPublishers.ofString("--limite\r\nesto no es un multipart")));

        assertError(respuesta, 415, "datos_invalidos");
    }

    // ---------------------------------------------------------------- límite de pedidos

    @Test
    void pasada_la_rafaga_es_429_con_retry_after_la_forma_de_los_errores_y_cors() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(get("/api/partida", null).statusCode()).as("pedido %d", i + 1).isEqualTo(401);
        }

        HttpResponse<String> respuesta = enviar(pedido("/api/partida", null).header("Origin", ORIGEN));

        assertError(respuesta, 429, "demasiados_pedidos");
        assertThat(cuerpo(respuesta).get("mensaje").asText()).isEqualTo(MENSAJE_GENERAL);
        // 5 por minuto: uno cada 12 segundos.
        assertThat(respuesta.headers().firstValue("Retry-After")).contains("12");
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Origin")).contains(ORIGEN);
        assertThat(respuesta.headers().firstValue("Access-Control-Expose-Headers").orElse(""))
                .containsIgnoringCase("Retry-After");
        assertHeadersDeSeguridad(respuesta);
    }

    @Test
    void pasado_el_retry_after_vuelve_a_dejar_pasar() throws Exception {
        for (int i = 0; i < 5; i++) {
            get("/api/partida", null);
        }
        HttpResponse<String> rechazado = get("/api/partida", null);
        assertThat(rechazado.statusCode()).isEqualTo(429);

        reloj.avanzar(Duration.ofSeconds(Long.parseLong(rechazado.headers().firstValue("Retry-After").orElseThrow())));

        assertThat(get("/api/partida", null).statusCode()).isEqualTo(401);
        assertThat(get("/api/partida", null).statusCode()).isEqualTo(429);
    }

    @Test
    void el_registro_tiene_su_propio_balde_mas_estricto() throws Exception {
        String jugador = registrar();
        assertThat(enviar(registro(0)).statusCode()).isEqualTo(200);

        HttpResponse<String> tercero = enviar(registro(0));

        assertError(tercero, 429, "demasiados_pedidos");
        assertThat(cuerpo(tercero).get("mensaje").asText()).isEqualTo(MENSAJE_REGISTRO);
        // 2 por hora: uno cada 30 minutos.
        assertThat(tercero.headers().firstValue("Retry-After")).contains("1800");
        // El resto de la API sigue andando para esa IP: el balde general todavía tiene tokens.
        assertThat(get("/api/partida", jugador).statusCode()).isEqualTo(200);
    }

    @Test
    void el_registro_tiene_ademas_un_techo_global_que_comparten_todas_las_ips() throws Exception {
        try {
            // Cada registro desde una IP distinta: ninguna toca su propio límite, pero entre todas agotan el global.
            HttpResponse<String> respuesta = null;
            for (int i = 0; i <= 30; i++) {
                respuesta = enviar(registro(0).setHeader("X-Real-IP", ipAlAzar()));
                if (respuesta.statusCode() != 200) {
                    break;
                }
            }

            assertError(respuesta, 429, "demasiados_pedidos");
            assertThat(cuerpo(respuesta).get("mensaje").asText()).isEqualTo(MENSAJE_REGISTRO_GLOBAL);
            // 30 por hora: uno cada 2 minutos como mucho (menos si el reloj ya avanzó en otro test).
            assertThat(Long.parseLong(respuesta.headers().firstValue("Retry-After").orElseThrow())).isBetween(1L, 120L);
            // Es solo el registro: el resto de la API sigue andando.
            assertThat(get("/api/partida", null).statusCode()).isEqualTo(401);
        } finally {
            // En una hora el balde global se llena otra vez, para los tests que registran después.
            reloj.avanzar(Duration.ofHours(1));
        }
    }

    @Test
    void las_otras_formas_de_escribir_la_ruta_del_registro_gastan_el_mismo_balde() throws Exception {
        // Spring MVC las lleva al mismo registro: si no gastaran del balde de registro, serían una forma de saltearlo.
        for (String ruta : List.of("/api/jugadores;x=1", "/api/%6Augadores")) {
            HttpResponse<String> respuesta = enviar(pedido(ruta, null)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(cuerpoDeRegistro(apodoUnico(), 0))));
            assertThat(respuesta.statusCode()).as(ruta).isEqualTo(200);
        }

        assertError(enviar(registro(0)), 429, "demasiados_pedidos");
    }

    @Test
    void las_preflight_de_cors_no_gastan_ningun_balde_y_siguen_andando_con_los_baldes_vacios() throws Exception {
        for (int i = 0; i < 10; i++) {
            HttpResponse<String> preflight = preflight("/api/jugadores");
            assertThat(preflight.statusCode()).isEqualTo(200);
            assertThat(preflight.headers().firstValue("Access-Control-Allow-Origin")).contains(ORIGEN);
        }
        assertThat(enviar(registro(0)).statusCode()).isEqualTo(200);
        assertThat(enviar(registro(0)).statusCode()).isEqualTo(200);
        assertThat(enviar(registro(0)).statusCode()).isEqualTo(429);
        while (get("/api/partida", null).statusCode() != 429) {
            // gasta lo que queda del balde general
        }

        HttpResponse<String> preflight = preflight("/api/jugadores");

        assertThat(preflight.statusCode()).isEqualTo(200);
        assertThat(preflight.headers().firstValue("Access-Control-Allow-Origin")).contains(ORIGEN);
        assertHeadersDeSeguridad(preflight);
    }

    @Test
    void cada_ip_del_header_de_confianza_tiene_su_balde_y_lo_que_antepone_el_cliente_no_cuenta() throws Exception {
        for (int i = 0; i < 5; i++) {
            get("/api/partida", null);
        }
        assertThat(get("/api/partida", null).statusCode()).isEqualTo(429);

        String otra = ipAlAzar();
        HttpResponse<String> desdeOtraIp = enviar(HttpRequest.newBuilder(URI.create(url("/api/partida")))
                .header("X-Real-IP", otra));
        HttpResponse<String> conOtraAdelante = enviar(HttpRequest.newBuilder(URI.create(url("/api/partida")))
                .header("X-Real-IP", otra + ", " + ip));

        assertThat(desdeOtraIp.statusCode()).isEqualTo(401);
        assertThat(conOtraAdelante.statusCode()).isEqualTo(429);
    }

    @Test
    void entrar_tiene_su_propio_balde_por_ip() throws Exception {
        // Apodos que no existen y distintos cada vez: así no entra en juego el límite por apodo.
        assertError(entrar(apodoUnico(), CLAVE), 401, "credenciales_invalidas");
        assertError(entrar(apodoUnico(), CLAVE), 401, "credenciales_invalidas");

        HttpResponse<String> tercero = entrar(apodoUnico(), CLAVE);

        assertError(tercero, 429, "demasiados_pedidos");
        assertThat(cuerpo(tercero).get("mensaje").asText()).isEqualTo(MENSAJE_LOGIN);
        // 2 cada 15 minutos: uno cada 7 minutos y medio.
        assertThat(tercero.headers().firstValue("Retry-After")).contains("450");
        // El resto de la API sigue andando para esa IP: el balde general todavía tiene tokens.
        assertThat(get("/api/partida", null).statusCode()).isEqualTo(401);
    }

    // ---------------------------------------------------------------- headers de seguridad

    @Test
    void todas_las_respuestas_llevan_los_headers_de_seguridad() throws Exception {
        HttpResponse<String> registro = enviar(registro(0));
        String jugador = token(registro);
        List<HttpResponse<String>> respuestas = List.of(
                registro,
                get("/api/partida", jugador),
                enviar(HttpRequest.newBuilder(URI.create(url("/api/partida"))).header("X-Real-IP", ip)),
                get("/api/no-existe", jugador),
                get("/no-existe", jugador),
                enviar(pedido("/api/jugadores", jugador).setHeader("X-Real-IP", ipAlAzar())),
                preflight("/api/partida"),
                enviar(pedido("/api/partida", jugador).header("Origin", "http://evil.example")),
                enviar(registro(TOPE + 1).setHeader("X-Real-IP", ipAlAzar())));
        // Gasta el balde general de esta IP, que ya hizo 4 pedidos a la API.
        HttpResponse<String> limitada = get("/api/partida", jugador);
        while (limitada.statusCode() != 429) {
            limitada = get("/api/partida", jugador);
        }

        assertThat(respuestas).extracting(HttpResponse::statusCode).containsExactly(200, 200, 401, 404, 404, 405,
                200, 403, 413);
        for (HttpResponse<String> respuesta : respuestas) {
            assertHeadersDeSeguridad(respuesta);
        }
        assertHeadersDeSeguridad(limitada);
    }

    @Test
    void hsts_solo_cuando_el_pedido_llego_por_https_segun_el_proxy() throws Exception {
        HttpResponse<String> porHttp = get("/api/partida", null);
        HttpResponse<String> porHttps = enviar(pedido("/api/partida", null).header("X-Forwarded-Proto", "https"));

        assertThat(porHttp.headers().firstValue("Strict-Transport-Security")).isEmpty();
        assertThat(porHttps.headers().firstValue("Strict-Transport-Security"))
                .contains("max-age=31536000; includeSubDomains");
        assertError(porHttps, 401, "sin_sesion");
    }

    // ---------------------------------------------------------------- CORS de las sesiones

    @Test
    void la_preflight_de_cerrar_sesion_con_authorization_esta_permitida() throws Exception {
        HttpResponse<String> respuesta = preflight("/api/sesiones/actual", "DELETE", "authorization");

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Origin")).contains(ORIGEN);
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Methods").orElse("")).contains("DELETE");
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Headers").orElse(""))
                .containsIgnoringCase("authorization");
    }

    // ---------------------------------------------------------------- sin administrador

    @Test
    void sin_admin_configurado_nadie_entra_como_admin() throws Exception {
        // Ni con el apodo y la contraseña que tendría un admin...
        assertError(entrar("jefa", "una-clave-larga-123"), 401, "credenciales_invalidas");

        // ...ni con una sesión de admin vigente que quedó de cuando sí había uno.
        String token = "token-de-un-admin-de-antes";
        jdbc.update("insert into sesion (hash_token, jugador_id, es_admin, creada_en, vence_en)"
                + " values (?, null, true, ?, ?)", tokens.hashDe(token), Timestamp.from(reloj.instant()),
                Timestamp.from(reloj.instant().plus(Duration.ofHours(1))));
        for (String ruta : List.of("/api/admin/jugadores", "/api/admin/jugadores/" + UUID.randomUUID()
                + "/estadisticas")) {
            assertError(get(ruta, token), 401, "sin_sesion");
        }
        // Y un jugador sigue sin entrar a las rutas del admin.
        assertError(get("/api/admin/jugadores", registrar()), 403, "prohibido");
    }

    // ---------------------------------------------------------------- límites de Tomcat

    @Test
    void headers_de_mas_de_8_KB_no_llegan_a_la_aplicacion() throws Exception {
        HttpResponse<String> respuesta = enviar(pedido("/api/partida", null)
                .header("X-Relleno", "a".repeat(9 * 1024)));

        assertThat(respuesta.statusCode()).isEqualTo(400);
        // La aplicación habría respondido 401 por la falta de token.
        assertThat(respuesta.body()).doesNotContain("sin_sesion");
    }

    // ---------------------------------------------------------------- ayudas

    private static String ipAlAzar() {
        ThreadLocalRandom azar = ThreadLocalRandom.current();
        return "10." + azar.nextInt(256) + "." + azar.nextInt(256) + "." + azar.nextInt(1, 255);
    }

    private String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    /**
     * Un pedido desde la IP de este test, como lo dejaría pasar el borde de Railway, con el token del jugador o sin
     * {@code Authorization} si es null.
     */
    private HttpRequest.Builder pedido(String ruta, String token) {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(url(ruta))).header("X-Real-IP", ip);
        if (token != null) {
            pedido.header("Authorization", "Bearer " + token);
        }
        return pedido;
    }

    private HttpResponse<String> get(String ruta, String token) throws IOException, InterruptedException {
        return enviar(pedido(ruta, token).GET());
    }

    private HttpResponse<String> enviar(HttpRequest.Builder pedido) throws IOException, InterruptedException {
        return http.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Un apodo que ningún otro test usa: todos comparten la base, y un apodo no se puede repetir. */
    private static String apodoUnico() {
        return "Ana-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Un registro válido con un apodo nuevo, rellenado con espacios hasta {@code largo} bytes si hace falta. */
    private HttpRequest.Builder registro(int largo) {
        return registro(apodoUnico(), largo);
    }

    private HttpRequest.Builder registro(String apodo, int largo) {
        return pedido("/api/jugadores", null)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(cuerpoDeRegistro(apodo, largo)));
    }

    /** El mismo registro sin {@code Content-Length}: viaja en chunks y el servidor no sabe el largo de antemano. */
    private HttpRequest.Builder registroEnChunks(String apodo, int largo) {
        byte[] cuerpo = cuerpoDeRegistro(apodo, largo);
        return pedido("/api/jugadores", null)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(cuerpo)));
    }

    private static byte[] cuerpoDeRegistro(String apodo, int largo) {
        String json = "{\"apodo\":\"" + apodo + "\",\"contrasena\":\"" + CLAVE + "\"}";
        return (json + " ".repeat(Math.max(0, largo - json.length()))).getBytes(StandardCharsets.UTF_8);
    }

    /** Registra a un jugador nuevo y devuelve el token de su sesión. */
    private String registrar() throws IOException, InterruptedException {
        HttpResponse<String> respuesta = enviar(registro(0));
        assertThat(respuesta.statusCode()).as(respuesta.body()).isEqualTo(200);
        return token(respuesta);
    }

    private static String token(HttpResponse<String> sesion) {
        return cuerpo(sesion).get("token").asText();
    }

    private HttpResponse<String> entrar(String apodo, String contrasena) throws IOException, InterruptedException {
        return enviar(pedido("/api/sesiones", null)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"apodo\":\"" + apodo + "\",\"contrasena\":\"" + contrasena + "\"}")));
    }

    private HttpResponse<String> preflight(String ruta) throws IOException, InterruptedException {
        return preflight(ruta, "POST", "content-type,authorization");
    }

    private HttpResponse<String> preflight(String ruta, String metodo, String headers)
            throws IOException, InterruptedException {
        return enviar(HttpRequest.newBuilder(URI.create(url(ruta)))
                .header("Origin", ORIGEN)
                .header("Access-Control-Request-Method", metodo)
                .header("Access-Control-Request-Headers", headers)
                .header("X-Real-IP", ip)
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody()));
    }

    /** Un pedido escrito a mano, para mandar lo que el cliente HTTP de Java no deja (como un chunk mal formado). */
    private RespuestaCruda enviarCrudo(String pedido) throws IOException {
        try (Socket socket = new Socket("localhost", puerto)) {
            socket.setSoTimeout(10_000);
            socket.getOutputStream().write(pedido.getBytes(StandardCharsets.ISO_8859_1));
            socket.getOutputStream().flush();
            return RespuestaCruda.de(socket.getInputStream().readAllBytes());
        }
    }

    /** Una respuesta HTTP/1.1 leída del socket, con el cuerpo ya sin chunks. */
    private record RespuestaCruda(int estado, Map<String, String> headers, String cuerpo) {

        static RespuestaCruda de(byte[] bytes) {
            String texto = new String(bytes, StandardCharsets.UTF_8);
            int finDeLaCabeza = texto.indexOf("\r\n\r\n");
            String[] lineas = texto.substring(0, finDeLaCabeza).split("\r\n");
            Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for (int i = 1; i < lineas.length; i++) {
                int dosPuntos = lineas[i].indexOf(':');
                headers.put(lineas[i].substring(0, dosPuntos).trim(), lineas[i].substring(dosPuntos + 1).trim());
            }
            String cuerpo = texto.substring(finDeLaCabeza + 4);
            if ("chunked".equalsIgnoreCase(headers.get("Transfer-Encoding"))) {
                cuerpo = sinChunks(cuerpo);
            }
            return new RespuestaCruda(Integer.parseInt(lineas[0].split(" ")[1]), headers, cuerpo);
        }

        private static String sinChunks(String chunks) {
            StringBuilder cuerpo = new StringBuilder();
            int desde = 0;
            while (true) {
                int finDelLargo = chunks.indexOf("\r\n", desde);
                int largo = Integer.parseInt(chunks.substring(desde, finDelLargo).trim(), 16);
                if (largo == 0) {
                    return cuerpo.toString();
                }
                cuerpo.append(chunks, finDelLargo + 2, finDelLargo + 2 + largo);
                desde = finDelLargo + 2 + largo + 2;
            }
        }
    }

    private static JsonNode cuerpo(HttpResponse<String> respuesta) {
        return JSON.readTree(respuesta.body());
    }

    /** La misma forma {"error", "mensaje"} que el resto de los errores de la API. */
    private static void assertError(HttpResponse<String> respuesta, int estado, String codigo) {
        assertThat(respuesta.statusCode()).as(respuesta.body()).isEqualTo(estado);
        assertThat(respuesta.headers().firstValue("Content-Type").orElse("")).startsWith("application/json");
        JsonNode json = cuerpo(respuesta);
        assertThat(json.propertyNames()).containsExactlyInAnyOrder("error", "mensaje");
        assertThat(json.get("error").asText()).isEqualTo(codigo);
        assertThat(json.get("mensaje").asText()).isNotBlank();
    }

    private static void assertHeadersDeSeguridad(HttpResponse<String> respuesta) {
        var headers = respuesta.headers();
        String cual =
                respuesta.request().method() + " " + respuesta.uri().getRawPath() + " -> " + respuesta.statusCode();
        assertThat(headers.firstValue("X-Content-Type-Options")).as(cual).contains("nosniff");
        assertThat(headers.firstValue("Cache-Control")).as(cual).contains("no-store");
        assertThat(headers.firstValue("Referrer-Policy")).as(cual).contains("no-referrer");
        assertThat(headers.firstValue("X-Frame-Options")).as(cual).contains("DENY");
    }

    /** Un reloj que solo avanza cuando el test lo dice; la aplicación lo toma del contexto. */
    static final class RelojManual extends Clock {

        private volatile Instant ahora = Instant.parse("2026-01-01T00:00:00Z");

        void avanzar(Duration cuanto) {
            ahora = ahora.plus(cuanto);
        }

        @Override
        public Instant instant() {
            return ahora;
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            throw new UnsupportedOperationException();
        }
    }
}
