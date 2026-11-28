package com.cleanarchgame.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Las defensas de la API frente a pedidos abusivos, por HTTP real: el tope del cuerpo, el límite de pedidos por IP y
 * las cabeceras de seguridad, y que los tres convivan con CORS. Los baldes son chicos para llegar al límite en pocos
 * pedidos, el reloj del límite lo mueve el test, y cada test pide desde su propia IP (el header de confianza es
 * {@code X-Real-IP}, como detrás del borde de Railway) para no gastar los baldes de otro. El tope del cuerpo es el de
 * {@code application.yml}.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "juego.limite.cabecera-ip=X-Real-IP",
        "juego.limite.general.rafaga=5",
        "juego.limite.general.recarga=5",
        "juego.limite.general.periodo=1m",
        "juego.limite.registro.rafaga=2",
        "juego.limite.registro.recarga=2",
        "juego.limite.registro.periodo=1h" })
@Import(ProteccionHttpTest.ConRelojManual.class)
@Testcontainers
class ProteccionHttpTest {

    private static final String ORIGEN = "http://localhost:5173";
    private static final int TOPE = 8 * 1024;
    private static final String MENSAJE_GENERAL =
            "Hiciste demasiados pedidos seguidos. Esperá un momento y volvé a intentar.";
    private static final String MENSAJE_REGISTRO =
            "Se registraron demasiados jugadores desde tu conexión. Probá de nuevo más tarde.";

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

    @TestConfiguration
    static class ConRelojManual {

        @Bean
        RelojManual reloj() {
            return new RelojManual();
        }
    }

    // ---------------------------------------------------------------- tope del cuerpo

    @Test
    void un_cuerpo_que_declara_mas_de_8_KB_es_413_con_la_forma_de_los_errores_y_cors() throws Exception {
        HttpResponse<String> respuesta = enviar(registro(UUID.randomUUID(), TOPE + 1).header("Origin", ORIGEN));

        assertError(respuesta, 413, "cuerpo_demasiado_grande");
        assertThat(cuerpo(respuesta).get("mensaje").asText()).isEqualTo("El cuerpo del pedido es demasiado grande");
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Origin")).contains(ORIGEN);
        assertCabecerasDeSeguridad(respuesta);
    }

    @Test
    void un_cuerpo_de_exactamente_8_KB_se_procesa() throws Exception {
        UUID jugador = UUID.randomUUID();

        HttpResponse<String> respuesta = enviar(registro(jugador, TOPE));

        assertThat(respuesta.statusCode()).as(respuesta.body()).isEqualTo(200);
        assertThat(cuerpo(respuesta).get("apodo").asText()).isEqualTo("Ana");
    }

    @Test
    void un_cuerpo_sin_content_length_que_se_pasa_al_leerlo_es_413() throws Exception {
        HttpResponse<String> respuesta =
                enviar(registroEnChunks(UUID.randomUUID(), TOPE + 1).header("Origin", ORIGEN));

        assertError(respuesta, 413, "cuerpo_demasiado_grande");
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Origin")).contains(ORIGEN);
        assertCabecerasDeSeguridad(respuesta);
    }

    @Test
    void un_cuerpo_sin_content_length_dentro_del_tope_llega_entero() throws Exception {
        UUID jugador = UUID.randomUUID();

        HttpResponse<String> respuesta = enviar(registroEnChunks(jugador, TOPE));

        assertThat(respuesta.statusCode()).as(respuesta.body()).isEqualTo(200);
        assertThat(cuerpo(respuesta).get("apodo").asText()).isEqualTo("Ana");
        assertThat(get("/api/partida", jugador).statusCode()).isEqualTo(200);
    }

    @Test
    void un_cuerpo_enorme_es_413_y_no_llega_a_tocar_la_partida() throws Exception {
        UUID jugador = UUID.randomUUID();
        assertThat(enviar(registro(jugador, 0)).statusCode()).isEqualTo(200);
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

    // ---------------------------------------------------------------- límite de pedidos

    @Test
    void pasada_la_rafaga_es_429_con_retry_after_la_forma_de_los_errores_y_cors() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(get("/api/partida", UUID.randomUUID()).statusCode()).as("pedido %d", i + 1).isEqualTo(404);
        }

        HttpResponse<String> respuesta = enviar(pedido("/api/partida", UUID.randomUUID()).header("Origin", ORIGEN));

        assertError(respuesta, 429, "demasiados_pedidos");
        assertThat(cuerpo(respuesta).get("mensaje").asText()).isEqualTo(MENSAJE_GENERAL);
        // 5 por minuto: uno cada 12 segundos.
        assertThat(respuesta.headers().firstValue("Retry-After")).contains("12");
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Origin")).contains(ORIGEN);
        assertThat(respuesta.headers().firstValue("Access-Control-Expose-Headers").orElse(""))
                .containsIgnoringCase("Retry-After");
        assertCabecerasDeSeguridad(respuesta);
    }

    @Test
    void pasado_el_retry_after_vuelve_a_dejar_pasar() throws Exception {
        for (int i = 0; i < 5; i++) {
            get("/api/partida", UUID.randomUUID());
        }
        HttpResponse<String> rechazado = get("/api/partida", UUID.randomUUID());
        assertThat(rechazado.statusCode()).isEqualTo(429);

        reloj.avanzar(Duration.ofSeconds(Long.parseLong(rechazado.headers().firstValue("Retry-After").orElseThrow())));

        assertThat(get("/api/partida", UUID.randomUUID()).statusCode()).isEqualTo(404);
        assertThat(get("/api/partida", UUID.randomUUID()).statusCode()).isEqualTo(429);
    }

    @Test
    void el_registro_tiene_su_propio_balde_mas_estricto() throws Exception {
        UUID jugador = UUID.randomUUID();
        assertThat(enviar(registro(jugador, 0)).statusCode()).isEqualTo(200);
        assertThat(enviar(registro(UUID.randomUUID(), 0)).statusCode()).isEqualTo(200);

        HttpResponse<String> tercero = enviar(registro(UUID.randomUUID(), 0));

        assertError(tercero, 429, "demasiados_pedidos");
        assertThat(cuerpo(tercero).get("mensaje").asText()).isEqualTo(MENSAJE_REGISTRO);
        // 2 por hora: uno cada 30 minutos.
        assertThat(tercero.headers().firstValue("Retry-After")).contains("1800");
        // El resto de la API sigue andando para esa IP: el balde general todavía tiene tokens.
        assertThat(get("/api/partida", jugador).statusCode()).isEqualTo(200);
    }

    @Test
    void las_otras_formas_de_escribir_la_ruta_del_registro_gastan_el_mismo_balde() throws Exception {
        // Spring MVC las lleva al mismo registro: si no gastaran del balde de registro, serían una forma de saltearlo.
        for (String ruta : List.of("/api/jugadores;x=1", "/api/%6Augadores")) {
            HttpResponse<String> respuesta = enviar(pedido(ruta, UUID.randomUUID())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"apodo\":\"Ana\"}")));
            assertThat(respuesta.statusCode()).as(ruta).isEqualTo(200);
        }

        assertError(enviar(registro(UUID.randomUUID(), 0)), 429, "demasiados_pedidos");
    }

    @Test
    void las_preflight_de_cors_no_gastan_ningun_balde_y_siguen_andando_con_los_baldes_vacios() throws Exception {
        for (int i = 0; i < 10; i++) {
            HttpResponse<String> preflight = preflight("/api/jugadores");
            assertThat(preflight.statusCode()).isEqualTo(200);
            assertThat(preflight.headers().firstValue("Access-Control-Allow-Origin")).contains(ORIGEN);
        }
        assertThat(enviar(registro(UUID.randomUUID(), 0)).statusCode()).isEqualTo(200);
        assertThat(enviar(registro(UUID.randomUUID(), 0)).statusCode()).isEqualTo(200);
        assertThat(enviar(registro(UUID.randomUUID(), 0)).statusCode()).isEqualTo(429);
        while (get("/api/partida", UUID.randomUUID()).statusCode() != 429) {
            // gasta lo que queda del balde general
        }

        HttpResponse<String> preflight = preflight("/api/jugadores");

        assertThat(preflight.statusCode()).isEqualTo(200);
        assertThat(preflight.headers().firstValue("Access-Control-Allow-Origin")).contains(ORIGEN);
        assertCabecerasDeSeguridad(preflight);
    }

    @Test
    void cada_ip_del_header_de_confianza_tiene_su_balde_y_lo_que_antepone_el_cliente_no_cuenta() throws Exception {
        for (int i = 0; i < 5; i++) {
            get("/api/partida", UUID.randomUUID());
        }
        assertThat(get("/api/partida", UUID.randomUUID()).statusCode()).isEqualTo(429);

        String otra = ipAlAzar();
        HttpResponse<String> desdeOtraIp = enviar(HttpRequest.newBuilder(URI.create(url("/api/partida")))
                .header("X-Jugador-Id", UUID.randomUUID().toString())
                .header("X-Real-IP", otra));
        HttpResponse<String> conOtraAdelante = enviar(HttpRequest.newBuilder(URI.create(url("/api/partida")))
                .header("X-Jugador-Id", UUID.randomUUID().toString())
                .header("X-Real-IP", otra + ", " + ip));

        assertThat(desdeOtraIp.statusCode()).isEqualTo(404);
        assertThat(conOtraAdelante.statusCode()).isEqualTo(429);
    }

    // ---------------------------------------------------------------- cabeceras de seguridad

    @Test
    void todas_las_respuestas_llevan_las_cabeceras_de_seguridad() throws Exception {
        UUID jugador = UUID.randomUUID();
        List<HttpResponse<String>> respuestas = List.of(
                enviar(registro(jugador, 0)),
                get("/api/partida", jugador),
                enviar(HttpRequest.newBuilder(URI.create(url("/api/partida"))).header("X-Real-IP", ip)),
                get("/api/no-existe", jugador),
                get("/no-existe", jugador),
                enviar(pedido("/api/jugadores", jugador).setHeader("X-Real-IP", ipAlAzar())),
                preflight("/api/partida"),
                enviar(pedido("/api/partida", jugador).header("Origin", "http://evil.example")),
                enviar(registro(UUID.randomUUID(), TOPE + 1).setHeader("X-Real-IP", ipAlAzar())));
        // Gasta el balde general de esta IP, que ya hizo 4 pedidos a la API.
        HttpResponse<String> limitada = get("/api/partida", jugador);
        while (limitada.statusCode() != 429) {
            limitada = get("/api/partida", jugador);
        }

        assertThat(respuestas).extracting(HttpResponse::statusCode).containsExactly(200, 200, 400, 404, 404, 405,
                200, 403, 413);
        for (HttpResponse<String> respuesta : respuestas) {
            assertCabecerasDeSeguridad(respuesta);
        }
        assertCabecerasDeSeguridad(limitada);
    }

    @Test
    void hsts_solo_cuando_el_pedido_llego_por_https_segun_el_proxy() throws Exception {
        UUID jugador = UUID.randomUUID();

        HttpResponse<String> porHttp = get("/api/partida", jugador);
        HttpResponse<String> porHttps = enviar(pedido("/api/partida", jugador).header("X-Forwarded-Proto", "https"));

        assertThat(porHttp.headers().firstValue("Strict-Transport-Security")).isEmpty();
        assertThat(porHttps.headers().firstValue("Strict-Transport-Security"))
                .contains("max-age=31536000; includeSubDomains");
        assertError(porHttps, 404, "no_encontrado");
    }

    // ---------------------------------------------------------------- límites de Tomcat

    @Test
    void cabeceras_de_mas_de_8_KB_no_llegan_a_la_aplicacion() throws Exception {
        HttpResponse<String> respuesta = enviar(pedido("/api/partida", UUID.randomUUID())
                .header("X-Relleno", "a".repeat(9 * 1024)));

        assertThat(respuesta.statusCode()).isEqualTo(400);
        assertThat(respuesta.body()).doesNotContain("no_encontrado");
    }

    // ---------------------------------------------------------------- ayudas

    private static String ipAlAzar() {
        ThreadLocalRandom azar = ThreadLocalRandom.current();
        return "10." + azar.nextInt(256) + "." + azar.nextInt(256) + "." + azar.nextInt(1, 255);
    }

    private String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    /** Un pedido desde la IP de este test, como lo dejaría pasar el borde de Railway. */
    private HttpRequest.Builder pedido(String ruta, UUID jugador) {
        return HttpRequest.newBuilder(URI.create(url(ruta)))
                .header("X-Jugador-Id", jugador.toString())
                .header("X-Real-IP", ip);
    }

    private HttpResponse<String> get(String ruta, UUID jugador) throws IOException, InterruptedException {
        return enviar(pedido(ruta, jugador).GET());
    }

    private HttpResponse<String> enviar(HttpRequest.Builder pedido) throws IOException, InterruptedException {
        return http.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Un registro válido, rellenado con espacios hasta {@code largo} bytes si hace falta. */
    private HttpRequest.Builder registro(UUID jugador, int largo) {
        return pedido("/api/jugadores", jugador)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(cuerpoDeRegistro(largo)));
    }

    /** El mismo registro sin {@code Content-Length}: viaja en chunks y el servidor no sabe el largo de antemano. */
    private HttpRequest.Builder registroEnChunks(UUID jugador, int largo) {
        byte[] cuerpo = cuerpoDeRegistro(largo);
        return pedido("/api/jugadores", jugador)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(cuerpo)));
    }

    private static byte[] cuerpoDeRegistro(int largo) {
        String json = "{\"apodo\":\"Ana\"}";
        return (json + " ".repeat(Math.max(0, largo - json.length()))).getBytes(StandardCharsets.UTF_8);
    }

    private HttpResponse<String> preflight(String ruta) throws IOException, InterruptedException {
        return enviar(HttpRequest.newBuilder(URI.create(url(ruta)))
                .header("Origin", ORIGEN)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type,x-jugador-id")
                .header("X-Real-IP", ip)
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody()));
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

    private static void assertCabecerasDeSeguridad(HttpResponse<String> respuesta) {
        var cabeceras = respuesta.headers();
        String cual =
                respuesta.request().method() + " " + respuesta.uri().getRawPath() + " -> " + respuesta.statusCode();
        assertThat(cabeceras.firstValue("X-Content-Type-Options")).as(cual).contains("nosniff");
        assertThat(cabeceras.firstValue("Cache-Control")).as(cual).contains("no-store");
        assertThat(cabeceras.firstValue("Referrer-Policy")).as(cual).contains("no-referrer");
        assertThat(cabeceras.firstValue("X-Frame-Options")).as(cual).contains("DENY");
    }

    /** Un reloj que solo avanza cuando el test lo dice; el límite de pedidos lo toma del contexto. */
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
