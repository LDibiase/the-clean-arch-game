package com.cleanarchgame.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.cleanarchgame.adapters.contenido.CalabozoYamlRepository;
import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.application.vista.VistaPartidaAssembler;
import com.cleanarchgame.domain.Calabozo;
import com.cleanarchgame.domain.Camino;
import com.cleanarchgame.domain.Efectividad;
import com.cleanarchgame.domain.Enemigo;
import com.cleanarchgame.domain.Hechizo;
import com.cleanarchgame.domain.Situacion;
import com.cleanarchgame.domain.TipoEnemigo;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * La API de punta a punta: HTTP real contra un puerto aleatorio, Postgres real (Testcontainers) y el contenido real:
 * se pelea el calabozo 1, se baja al 2 y se juega la partida entera, con El Monolito por los dos caminos. El test sabe
 * cuál es el hechizo crítico leyendo el YAML directamente, nunca desde la API.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "juego.repo-url=" + JuegoApiTest.REPO_URL)
@Testcontainers
class JuegoApiTest {

    static final String REPO_URL = "https://example.com/the-clean-arch-game";

    private static final String SLIME = "c1-slime-sql";
    private static final String DUENDE = "c1-duende-validaciones";
    private static final String BOSS = "c1-controller-obeso";
    private static final List<String> ENEMIGOS_EN_ORDEN = List.of(SLIME, DUENDE, BOSS);
    private static final String MONOLITO = "c6-monolito";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    /** Lo que el test sabe del contenido, leído del YAML y no de la API. */
    private static final CalabozoYamlRepository CONTENIDO = new CalabozoYamlRepository();

    private static final String LOGGER_DEL_HANDLER = "com.cleanarchgame.adapters.web.GlobalExceptionHandler";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    /** Spies que dejan provocar fallos reales en medio de un caso de uso; sin stubs se comportan como los reales. */
    @MockitoSpyBean
    CalabozoRepository calabozos;

    @MockitoSpyBean
    VistaPartidaAssembler assembler;

    // ---------------------------------------------------------------- flujo completo

    @Test
    void flujo_feliz_calabozo_1() throws Exception {
        UUID jugador = UUID.randomUUID();
        Resp registro = registrar(jugador, "Ana");
        assertThat(registro.status).isEqualTo(200);
        assertThat(registro.json.get("apodo").asText()).isEqualTo("Ana");
        assertThat(registro.json.get("calabozo").get("numero").asInt()).isEqualTo(1);
        assertThat(registro.json.get("calabozo").get("enemigos")).hasSize(3);
        assertThat(registro.json.get("puedeBajar").asBoolean()).isFalse();

        int lanzados = 0;
        for (String enemigoId : ENEMIGOS_EN_ORDEN) {
            Resp inicio = iniciar(jugador, enemigoId);
            assertThat(inicio.status).isEqualTo(200);
            JsonNode combate = inicio.json.get("combate");
            assertThat(combate.get("enemigoId").asText()).isEqualTo(enemigoId);
            assertThat(combate.get("estado").asText()).isEqualTo("EN_CURSO");
            assertThat(combate.get("corazones").asInt()).isEqualTo(5);
            // La ronda cuenta los hechizos de toda la partida: cada combate empieza donde terminó el anterior.
            assertThat(combate.get("ronda").asInt()).isEqualTo(lanzados);

            JsonNode partida = inicio.json;
            while ("EN_CURSO".equals(partida.get("combate").get("estado").asText())) {
                int vidaAntes = partida.get("combate").get("vidaEnemigo").asInt();
                Resp ronda = lanzar(jugador, partida, hechizoCritico(partida));
                lanzados++;
                assertThat(ronda.status).isEqualTo(200);
                assertThat(ronda.json.get("efectividad").asText()).isEqualTo("CRITICO");
                assertThat(ronda.json.get("danio").asInt()).isEqualTo(2);
                partida = ronda.json.get("partida");
                assertThat(partida.get("combate").get("vidaEnemigo").asInt()).isEqualTo(vidaAntes - 2);
            }
            assertThat(partida.get("combate").get("estado").asText()).isEqualTo("GANADO");
        }

        Resp final_ = get("/api/partida", jugador.toString());
        assertThat(final_.json.get("calabozo").get("enemigos").valueStream()
                .allMatch(e -> e.get("vencido").asBoolean())).isTrue();
        assertThat(final_.json.get("puedeBajar").asBoolean()).isTrue();

        Resp bajada = bajar(jugador);
        assertThat(bajada.status).isEqualTo(200);
        assertThat(bajada.json.get("calabozo").get("numero").asInt()).isEqualTo(2);
        assertThat(bajada.json.has("combate")).isTrue();
        assertThat(bajada.json.get("combate").isNull()).isTrue();
        assertThat(bajada.json.get("puedeBajar").asBoolean()).isFalse();
        // Los enemigos del calabozo 2, en el orden del contenido y ninguno vencido todavía.
        JsonNode enemigos = bajada.json.get("calabozo").get("enemigos");
        assertThat(enemigos.valueStream().map(e -> e.get("id").asText()).toList())
                .containsExactlyElementsOf(new CalabozoYamlRepository().buscar(2).enemigos().stream()
                        .map(Enemigo::id).toList());
        assertThat(enemigos.valueStream().noneMatch(e -> e.get("vencido").asBoolean())).isTrue();
    }

    @Test
    void partida_completa_por_ambos_caminos() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        llegarAlMonolito(jugador);

        JsonNode enLaEleccion = pelearHastaElegirCamino(jugador);
        assertThat(enLaEleccion.get("terminada").asBoolean()).isFalse();
        assertSinRepoUrl(enLaEleccion);

        JsonNode porEstrangular = vencerPorElCamino(jugador, Camino.ESTRANGULAR);
        assertThat(porEstrangular.get("terminada").asBoolean()).isTrue();
        assertThat(porEstrangular.get("caminoElegido").asText()).isEqualTo("ESTRANGULAR");
        assertThat(porEstrangular.get("repoUrl").asText()).isEqualTo(REPO_URL);
        assertThat(porEstrangular.get("puedeBajar").asBoolean()).isFalse();

        // Terminada la partida, El Monolito se puede volver a pelear para probar el otro camino.
        pelearHastaElegirCamino(jugador);
        JsonNode porRefactor = vencerPorElCamino(jugador, Camino.REFACTOR_INTERNO);
        assertThat(porRefactor.get("terminada").asBoolean()).isTrue();
        assertThat(porRefactor.get("caminoElegido").asText()).isEqualTo("REFACTOR_INTERNO");
        assertThat(porRefactor.get("repoUrl").asText()).isEqualTo(REPO_URL);
    }

    @Test
    void los_casos_de_uso_corren_dentro_de_una_transaccion() throws Exception {
        // PartidaJpaRepository exige una transacción (MANDATORY): si el adapter web no la abriera, la lectura y la
        // escritura terminarían en 500 en lugar de 200.
        UUID jugador = UUID.randomUUID();
        assertThat(registrar(jugador, "Ana").status).isEqualTo(200); // escritura: buscar + guardar
        assertThat(get("/api/partida", jugador.toString()).status).isEqualTo(200); // lectura: solo buscar
        assertThat(iniciar(jugador, SLIME).status).isEqualTo(200); // lectura + escritura
    }

    @Test
    void registrar_dos_veces_devuelve_la_misma_partida() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        Resp enCombate = iniciar(jugador, SLIME);

        Resp otraVez = registrar(jugador, "Otro");

        assertThat(otraVez.status).isEqualTo(200);
        assertThat(otraVez.json.get("apodo").asText()).isEqualTo("Ana");
        assertThat(otraVez.json).isEqualTo(enCombate.json);
    }

    // ---------------------------------------------------------------- lo que el servidor no revela

    @Test
    void la_respuesta_no_filtra_efectividad() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        Resp inicio = iniciar(jugador, SLIME);

        Resp lectura = get("/api/partida", jugador.toString());

        for (Resp respuesta : List.of(inicio, lectura)) {
            assertThat(respuesta.json.get("combate").get("situacion")).isNotNull();
            assertThat(respuesta.body).doesNotContain("efectividad", "CRITICO", "PARCIAL", "explicacion");
        }

        // Aun después de una ronda, que sí trae las otras opciones, leer la partida no las trae.
        Resp ronda = lanzar(jugador, inicio.json, hechizoCritico(inicio.json));
        assertThat(ronda.json.get("otrasOpciones")).isNotEmpty();
        Resp despues = get("/api/partida", jugador.toString());
        assertThat(despues.body).doesNotContain("efectividad", "CRITICO", "PARCIAL", "explicacion", "otrasOpciones");
    }

    @Test
    void un_critico_trae_las_otras_opciones_y_un_error_no() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        Resp inicio = iniciar(jugador, SLIME);
        Situacion situacion = situacionDe(inicio.json);
        Hechizo critico = hechizoConEfectividad(inicio.json, Efectividad.CRITICO);

        Resp acierto = lanzar(jugador, inicio.json, critico.id());

        List<Hechizo> esperadas = new ArrayList<>();
        for (Efectividad efectividad : List.of(Efectividad.CRITICO, Efectividad.PARCIAL, Efectividad.ERROR)) {
            situacion.hechizos().stream()
                    .filter(h -> h.efectividad() == efectividad && !h.id().equals(critico.id()))
                    .forEach(esperadas::add);
        }
        JsonNode otras = acierto.json.get("otrasOpciones");
        assertThat(otras).hasSize(esperadas.size());
        for (int i = 0; i < esperadas.size(); i++) {
            assertThat(otras.get(i).propertyNames()).containsExactlyInAnyOrder("nombre", "efectividad", "explicacion");
            assertThat(otras.get(i).get("nombre").asText()).isEqualTo(esperadas.get(i).nombre());
            assertThat(otras.get(i).get("efectividad").asText()).isEqualTo(esperadas.get(i).efectividad().name());
            assertThat(otras.get(i).get("explicacion").asText()).isEqualTo(esperadas.get(i).explicacion());
        }

        Resp otraSituacion = get("/api/partida", jugador.toString());
        Hechizo error = hechizoConEfectividad(otraSituacion.json, Efectividad.ERROR);
        Resp fallo = lanzar(jugador, otraSituacion.json, error.id());
        assertThat(fallo.json.get("efectividad").asText()).isEqualTo("ERROR");
        assertThat(fallo.json.get("otrasOpciones")).isEmpty();
    }

    @Test
    void recargar_devuelve_la_misma_situacion() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        Resp inicio = iniciar(jugador, SLIME);

        Resp primera = get("/api/partida", jugador.toString());
        Resp segunda = get("/api/partida", jugador.toString());

        assertThat(primera.json).isEqualTo(inicio.json);
        assertThat(segunda.json).isEqualTo(inicio.json);

        // También después de una ronda: recargar muestra lo mismo que la respuesta del lanzamiento.
        Resp ronda = lanzar(jugador, inicio.json, hechizoCritico(inicio.json));
        assertThat(get("/api/partida", jugador.toString()).json).isEqualTo(ronda.json.get("partida"));
        assertThat(get("/api/partida", jugador.toString()).json).isEqualTo(ronda.json.get("partida"));
    }

    // ---------------------------------------------------------------- contenido que cambió con un combate guardado

    @Test
    void un_combate_guardado_que_el_contenido_ya_no_reconoce_no_traba_la_partida() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        iniciar(jugador, SLIME);

        // Un deploy renombró una letra de la situación en curso: la partida se sigue viendo, con las letras de ahora.
        jdbc.update("update partida set combate_orden_hechizos = 'z,y,x,w' where jugador_id = ?", jugador);
        Resp conOrdenVencido = get("/api/partida", jugador.toString());
        assertThat(conOrdenVencido.status).as(conOrdenVencido.body).isEqualTo(200);
        assertThat(lanzar(jugador, conOrdenVencido.json, hechizoCritico(conOrdenVencido.json)).status).isEqualTo(200);

        // Otro deploy renombró al enemigo: el combate se descarta y el siguiente en orden se puede enfrentar.
        jdbc.update("update partida set combate_enemigo_id = 'c1-ya-no-existe' where jugador_id = ?", jugador);
        Resp sinEnemigo = get("/api/partida", jugador.toString());
        assertThat(sinEnemigo.status).as(sinEnemigo.body).isEqualTo(200);
        assertThat(sinEnemigo.json.get("combate").isNull()).isTrue();
        assertThat(iniciar(jugador, SLIME).status).isEqualTo(200);
    }

    // ---------------------------------------------------------------- identidad del jugador

    @Test
    void sin_header_400() throws Exception {
        assertError(request("GET", "/api/partida", null, null), 400, "jugador_invalido");
        assertError(request("POST", "/api/jugadores", null, "{\"apodo\":\"Ana\"}"), 400, "jugador_invalido");
        assertError(request("POST", "/api/combates", null, "{\"enemigoId\":\"" + SLIME + "\"}"), 400,
                "jugador_invalido");
        assertError(request("POST", "/api/combates/actual/hechizos", null, "{\"ronda\":0,\"hechizoId\":\"a\"}"),
                400, "jugador_invalido");
        assertError(request("POST", "/api/combates/actual/camino", null, "{\"camino\":\"ESTRANGULAR\"}"), 400,
                "jugador_invalido");
        assertError(request("POST", "/api/partida/bajar", null, null), 400, "jugador_invalido");
    }

    @Test
    void header_no_uuid_400() throws Exception {
        assertError(request("GET", "/api/partida", "no-soy-un-uuid", null), 400, "jugador_invalido");
        assertError(request("POST", "/api/jugadores", "123", "{\"apodo\":\"Ana\"}"), 400, "jugador_invalido");
        // UUID.fromString los acepta, pero no son un UUID canónico.
        assertError(get("/api/partida", "1-2-3-4-5"), 400, "jugador_invalido");
        assertError(get("/api/partida", "+1-2-3-4-5"), 400, "jugador_invalido");
    }

    @Test
    void jugador_desconocido_404() throws Exception {
        String desconocido = UUID.randomUUID().toString();
        assertError(get("/api/partida", desconocido), 404, "no_encontrado");
        assertError(request("POST", "/api/combates", desconocido, "{\"enemigoId\":\"" + SLIME + "\"}"), 404,
                "no_encontrado");
        assertError(request("POST", "/api/combates/actual/hechizos", desconocido,
                "{\"ronda\":0,\"hechizoId\":\"a\"}"), 404, "no_encontrado");
        assertError(request("POST", "/api/partida/bajar", desconocido, null), 404, "no_encontrado");
    }

    // ---------------------------------------------------------------- datos inválidos

    @Test
    void apodo_vacio_400() throws Exception {
        assertError(registrar(UUID.randomUUID(), ""), 400, "datos_invalidos");
        assertError(registrar(UUID.randomUUID(), "   "), 400, "datos_invalidos");
    }

    @Test
    void apodo_de_21_caracteres_400() throws Exception {
        assertError(registrar(UUID.randomUUID(), "a".repeat(21)), 400, "datos_invalidos");
        assertThat(registrar(UUID.randomUUID(), "a".repeat(20)).status).isEqualTo(200);
    }

    @Test
    void cuerpos_invalidos_400() throws Exception {
        String jugador = UUID.randomUUID().toString();
        assertError(request("POST", "/api/jugadores", jugador, "esto no es json"), 400, "datos_invalidos");
        assertError(request("POST", "/api/jugadores", jugador, "{}"), 400, "datos_invalidos");
        assertError(request("POST", "/api/jugadores", jugador, null), 400, "datos_invalidos");
        assertError(request("POST", "/api/combates", jugador, "{}"), 400, "datos_invalidos");
        assertError(request("POST", "/api/combates/actual/hechizos", jugador, "{}"), 400, "datos_invalidos");
        // Sin la ronda que vio el jugador no se puede saber si el pedido es uno repetido.
        assertError(request("POST", "/api/combates/actual/hechizos", jugador, "{\"hechizoId\":\"a\"}"), 400,
                "datos_invalidos");
        assertError(request("POST", "/api/combates/actual/hechizos", jugador, "{\"ronda\":0}"), 400,
                "datos_invalidos");
        assertError(request("POST", "/api/combates/actual/hechizos", jugador,
                "{\"ronda\":\"cero\",\"hechizoId\":\"a\"}"), 400, "datos_invalidos");
        assertError(request("POST", "/api/combates/actual/camino", jugador, "{}"), 400, "datos_invalidos");
    }

    @Test
    void camino_desconocido_400() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        Resp respuesta = request("POST", "/api/combates/actual/camino", jugador.toString(),
                "{\"camino\":\"VOLAR\"}");
        assertError(respuesta, 400, "datos_invalidos");
        // El mensaje es el del controller, en español, y no el de Camino.valueOf; no repite lo que mandó el cliente.
        assertThat(respuesta.json.get("mensaje").asText())
                .isEqualTo("Ese camino no existe: los caminos son ESTRANGULAR y REFACTOR_INTERNO");
    }

    @Test
    void un_id_de_mas_de_100_caracteres_es_400_y_no_vuelve_en_la_respuesta() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        String largo = "c1-" + "x".repeat(98);
        Resp enemigo = iniciar(jugador, largo);
        assertError(enemigo, 400, "datos_invalidos");
        assertThat(enemigo.body).doesNotContain(largo);

        Resp inicio = iniciar(jugador, SLIME);
        // Casi el tope del cuerpo (8 KB): uno más grande ni llega al controller, ver ProteccionHttpTest.
        String enorme = "a".repeat(8_000);
        Resp hechizo = lanzar(jugador, inicio.json, enorme);
        assertError(hechizo, 400, "datos_invalidos");
        assertThat(hechizo.body.length()).isLessThan(200);
        assertThat(get("/api/partida", jugador.toString()).json).isEqualTo(inicio.json);
    }

    @Test
    void con_100_caracteres_el_id_se_procesa_pero_el_error_no_lo_repite() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        String justo = "c1-" + "x".repeat(97);

        Resp enemigo = iniciar(jugador, justo);
        assertError(enemigo, 409, "regla_violada");
        assertThat(enemigo.body).doesNotContain(justo);

        Resp inicio = iniciar(jugador, SLIME);
        Resp hechizo = lanzar(jugador, inicio.json, "hechizo-que-no-existe");
        assertError(hechizo, 409, "regla_violada");
        assertThat(hechizo.body).doesNotContain("hechizo-que-no-existe");
    }

    // ---------------------------------------------------------------- reglas del juego

    @Test
    void hechizo_ajeno_409_y_estado_intacto() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        iniciar(jugador, SLIME);
        Resp antes = get("/api/partida", jugador.toString());

        assertError(lanzar(jugador, antes.json, "hechizo-que-no-existe"), 409, "regla_violada");

        assertThat(get("/api/partida", jugador.toString()).json).isEqualTo(antes.json);
    }

    @Test
    void lanzar_sin_combate_409() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        assertError(lanzarEnLaRonda(jugador, 0, "a"), 409, "regla_violada");
        assertError(request("POST", "/api/combates/actual/camino", jugador.toString(),
                "{\"camino\":\"ESTRANGULAR\"}"), 409, "regla_violada");
    }

    @Test
    void enemigo_fuera_de_orden_409() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        Resp antes = get("/api/partida", jugador.toString());

        assertError(iniciar(jugador, DUENDE), 409, "regla_violada");
        assertError(iniciar(jugador, BOSS), 409, "regla_violada");
        assertError(iniciar(jugador, "enemigo-inexistente"), 409, "regla_violada");

        assertThat(get("/api/partida", jugador.toString()).json).isEqualTo(antes.json);
    }

    @Test
    void no_se_puede_iniciar_otro_combate_con_uno_abierto_409() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        iniciar(jugador, SLIME);
        assertError(iniciar(jugador, SLIME), 409, "regla_violada");
    }

    @Test
    void bajar_sin_vencer_al_boss_409() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        assertError(bajar(jugador), 409, "regla_violada");

        // Vencer a los menores no alcanza: hay que vencer al boss.
        ganar(jugador, SLIME);
        ganar(jugador, DUENDE);
        assertError(bajar(jugador), 409, "regla_violada");

        // Control positivo: vencido el boss, la misma partida sí baja. Los 409 de arriba venían de esa regla y no
        // de que faltara un calabozo más abajo.
        ganar(jugador, BOSS);
        Resp bajada = bajar(jugador);
        assertThat(bajada.status).isEqualTo(200);
        assertThat(bajada.json.get("calabozo").get("numero").asInt()).isEqualTo(2);
    }

    @Test
    void bajar_desde_el_ultimo_calabozo_409() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        llegarAlMonolito(jugador);
        pelearHastaElegirCamino(jugador);
        vencerPorElCamino(jugador, Camino.ESTRANGULAR);
        Resp antes = get("/api/partida", jugador.toString());
        assertThat(antes.json.get("terminada").asBoolean()).isTrue();

        assertError(bajar(jugador), 409, "regla_violada");

        assertThat(get("/api/partida", jugador.toString()).json).isEqualTo(antes.json);
    }

    @Test
    void reenviar_un_critico_es_409_y_no_se_juega_contra_la_situacion_siguiente() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        Resp inicio = iniciar(jugador, SLIME);
        String hechizoId = hechizoCritico(inicio.json);
        int vidaInicial = inicio.json.get("combate").get("vidaEnemigo").asInt();

        Resp primera = lanzar(jugador, inicio.json, hechizoId);
        assertThat(primera.status).isEqualTo(200);
        JsonNode despuesDelPrimero = primera.json.get("partida");
        assertThat(despuesDelPrimero.get("combate").get("vidaEnemigo").asInt()).isEqualTo(vidaInicial - 2);
        assertThat(despuesDelPrimero.get("combate").get("ronda").asInt()).isEqualTo(1);
        // En el calabozo 1 los ids a..d se repiten en cada situación: sin la ronda, el mismo pedido sería un
        // lanzamiento válido contra la situación nueva.
        assertThat(despuesDelPrimero.get("combate").get("situacion").get("hechizos").valueStream()
                .map(h -> h.get("id").asText()).toList()).contains(hechizoId);

        Resp reenvio = lanzar(jugador, inicio.json, hechizoId);

        assertError(reenvio, 409, "regla_violada");
        assertThat(get("/api/partida", jugador.toString()).json).isEqualTo(despuesDelPrimero);
    }

    @Test
    void reenviar_un_error_es_409_y_no_cuesta_un_segundo_corazon() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        Resp inicio = iniciar(jugador, SLIME);
        String malo = hechizoConEfectividad(inicio.json, Efectividad.ERROR).id();

        Resp primera = lanzar(jugador, inicio.json, malo);
        assertThat(primera.status).isEqualTo(200);
        JsonNode despuesDelPrimero = primera.json.get("partida");
        assertThat(despuesDelPrimero.get("combate").get("corazones").asInt()).isEqualTo(4);

        // Tras un error la situación se repite, con los mismos hechizos: el reenvío costaría otro corazón.
        Resp reenvio = lanzar(jugador, inicio.json, malo);

        assertError(reenvio, 409, "regla_violada");
        assertThat(get("/api/partida", jugador.toString()).json).isEqualTo(despuesDelPrimero);
    }

    @Test
    void una_ronda_del_combate_anterior_es_409_contra_el_siguiente_enemigo_y_no_cambia_nada() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        // Una pestaña vieja se queda con esta pantalla: la primera ronda contra el slime.
        Resp contraElSlime = iniciar(jugador, SLIME);
        int rondaVieja = contraElSlime.json.get("combate").get("ronda").asInt();
        JsonNode slimeVencido = lanzarCriticosMientrasSigaEnCurso(jugador, contraElSlime.json);
        assertThat(slimeVencido.get("combate").get("estado").asText()).isEqualTo("GANADO");

        Resp contraElDuende = iniciar(jugador, DUENDE);
        assertThat(contraElDuende.status).as(contraElDuende.body).isEqualTo(200);
        assertThat(contraElDuende.json.get("combate").get("ronda").asInt())
                .isEqualTo(slimeVencido.get("combate").get("ronda").asInt());

        // La pestaña vieja lanza con su ronda una letra que el duende también tiene: si valiera, sería un error contra
        // una situación que el jugador no vio, y le costaría un corazón.
        String malo = hechizoConEfectividad(contraElDuende.json, Efectividad.ERROR).id();
        Resp vieja = lanzarEnLaRonda(jugador, rondaVieja, malo);

        assertError(vieja, 409, "regla_violada");
        assertThat(get("/api/partida", jugador.toString()).json).isEqualTo(contraElDuende.json);
    }

    @Test
    void un_hechizo_erroneo_cuesta_un_corazon_y_no_hace_danio() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        Resp inicio = iniciar(jugador, SLIME);
        Hechizo malo = hechizoConEfectividad(inicio.json, Efectividad.ERROR);

        Resp ronda = lanzar(jugador, inicio.json, malo.id());

        assertThat(ronda.status).isEqualTo(200);
        assertThat(ronda.json.get("efectividad").asText()).isEqualTo("ERROR");
        assertThat(ronda.json.get("danio").asInt()).isZero();
        assertThat(ronda.json.get("partida").get("combate").get("corazones").asInt()).isEqualTo(4);
        assertThat(ronda.json.get("partida").get("combate").get("vidaEnemigo").asInt())
                .isEqualTo(inicio.json.get("combate").get("vidaEnemigo").asInt());
    }

    // ---------------------------------------------------------------- errores del servidor y concurrencia

    @Test
    void conflicto_de_version_409() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        Resp inicio = iniciar(jugador, SLIME);
        // Mientras el caso de uso tiene la partida leída, otra escritura confirma y sube la versión de la fila.
        AtomicBoolean yaLoHizo = new AtomicBoolean();
        doAnswer(invocacion -> {
            if (yaLoHizo.compareAndSet(false, true)) {
                jdbc.update("update partida set version = version + 1 where jugador_id = ?", jugador);
            }
            return invocacion.callRealMethod();
        }).when(calabozos).buscar(anyInt());

        Resp ronda = lanzar(jugador, inicio.json, hechizoCritico(inicio.json));

        assertThat(yaLoHizo).isTrue();
        assertError(ronda, 409, "conflicto");
        assertThat(ronda.json.get("mensaje").asText())
                .isEqualTo("La partida cambió mientras la modificabas. Recargá e intentá de nuevo.");
        // El lanzamiento perdedor no se guardó.
        assertThat(get("/api/partida", jugador.toString()).json).isEqualTo(inicio.json);
    }

    @Test
    void registro_simultaneo_del_mismo_jugador_409() throws Exception {
        UUID jugador = UUID.randomUUID();
        // Entre el "no existe" y el commit, otro registro del mismo jugador confirma su fila.
        AtomicBoolean yaLoHizo = new AtomicBoolean();
        doAnswer(invocacion -> {
            if (yaLoHizo.compareAndSet(false, true)) {
                jdbc.update("insert into partida (jugador_id, apodo, calabozo_actual, enemigos_vencidos, terminada,"
                        + " version, actualizada_en) values (?, 'Otro', 1, '', false, 0, now())", jugador);
            }
            return invocacion.callRealMethod();
        }).when(assembler).ensamblar(any());

        Resp registro = registrar(jugador, "Ana");

        assertThat(yaLoHizo).isTrue();
        assertError(registro, 409, "conflicto");
    }

    @Test
    void error_inesperado_no_filtra_detalles() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        doThrow(new IllegalStateException("secreto-interno jdbc:postgresql://host/db")).when(calabozos)
                .buscar(anyInt());
        ListAppender<ILoggingEvent> registro = capturarLogDelHandler();
        try {
            Resp respuesta = iniciar(jugador, SLIME);

            assertError(respuesta, 500, "error_interno");
            assertThat(respuesta.json.get("mensaje").asText())
                    .isEqualTo("Ocurrió un error inesperado. Intentá de nuevo más tarde.");
            assertThat(respuesta.body).doesNotContain("secreto-interno", "jdbc", "IllegalStateException", "at com.",
                    "stackTrace", "trace");
            assertLogueado(registro, "secreto-interno");
        } finally {
            liberarLogDelHandler(registro);
        }
    }

    @Test
    void un_illegal_argument_de_un_caso_de_uso_es_un_bug_y_da_500_sin_filtrar_el_mensaje() throws Exception {
        UUID jugador = UUID.randomUUID();
        registrar(jugador, "Ana");
        doThrow(new IllegalArgumentException("El calabozo 7 no es el actual (1) secreto-interno")).when(calabozos)
                .buscar(anyInt());
        ListAppender<ILoggingEvent> registro = capturarLogDelHandler();
        try {
            Resp respuesta = iniciar(jugador, SLIME);

            assertError(respuesta, 500, "error_interno");
            assertThat(respuesta.body).doesNotContain("secreto-interno", "calabozo 7");
            assertLogueado(registro, "secreto-interno");
        } finally {
            liberarLogDelHandler(registro);
        }
    }

    @Test
    void ruta_inexistente_404_y_metodo_no_permitido_405_con_la_misma_forma() throws Exception {
        assertError(get("/api/no-existe", UUID.randomUUID().toString()), 404, "no_encontrado");
        assertError(get("/api/jugadores", UUID.randomUUID().toString()), 405, "metodo_no_permitido");
    }

    // ---------------------------------------------------------------- CORS

    @Test
    void cors_permite_el_origen_configurado() throws Exception {
        HttpResponse<String> respuesta = preflight("http://localhost:5173", "POST", "content-type,x-jugador-id");

        assertThat(respuesta.statusCode()).isEqualTo(200);
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Origin")).contains("http://localhost:5173");
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Methods").orElse("")).contains("POST");
    }

    @Test
    void cors_no_permite_un_origen_no_configurado() throws Exception {
        HttpResponse<String> respuesta = preflight("http://evil.example", "POST", "content-type");

        assertThat(respuesta.statusCode()).isEqualTo(403);
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

    @Test
    void cors_no_permite_otros_metodos_ni_headers() throws Exception {
        HttpResponse<String> metodo = preflight("http://localhost:5173", "DELETE", "content-type");
        assertThat(metodo.statusCode()).isEqualTo(403);
        assertThat(metodo.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();

        HttpResponse<String> header = preflight("http://localhost:5173", "POST", "x-otro-header");
        assertThat(header.statusCode()).isEqualTo(403);
        assertThat(header.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

    @Test
    void una_peticion_real_de_un_origen_no_configurado_no_recibe_permiso() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url("/api/partida")))
                .header("Origin", "http://evil.example")
                .header("X-Jugador-Id", UUID.randomUUID().toString())
                .GET().build();
        HttpResponse<String> respuesta = http.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(respuesta.statusCode()).isEqualTo(403);
        assertThat(respuesta.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();
    }

    // ---------------------------------------------------------------- ayudas

    /** Engancha un appender al handler y le quita la consola: un 500 provocado a propósito no ensucia la salida. */
    private static ListAppender<ILoggingEvent> capturarLogDelHandler() {
        Logger logger = (Logger) LoggerFactory.getLogger(LOGGER_DEL_HANDLER);
        ListAppender<ILoggingEvent> registro = new ListAppender<>();
        registro.start();
        logger.addAppender(registro);
        logger.setAdditive(false);
        return registro;
    }

    private static void liberarLogDelHandler(ListAppender<ILoggingEvent> registro) {
        Logger logger = (Logger) LoggerFactory.getLogger(LOGGER_DEL_HANDLER);
        logger.detachAppender(registro);
        logger.setAdditive(true);
    }

    /** El detalle no va al cliente pero sí queda en el log del servidor, con la excepción. */
    private static void assertLogueado(ListAppender<ILoggingEvent> registro, String fragmento) {
        assertThat(registro.list).anyMatch(e -> e.getLevel() == Level.ERROR
                && e.getThrowableProxy() != null
                && e.getThrowableProxy().getMessage().contains(fragmento));
    }

    private record Resp(int status, String body, JsonNode json) {}

    private String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    private Resp get(String ruta, String jugador) throws IOException, InterruptedException {
        return request("GET", ruta, jugador, null);
    }

    private Resp request(String metodo, String ruta, String jugador, String cuerpo)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url(ruta)));
        if (jugador != null) {
            builder.header("X-Jugador-Id", jugador);
        }
        if (cuerpo != null) {
            builder.header("Content-Type", "application/json");
            builder.method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo));
        } else if ("POST".equals(metodo)) {
            builder.header("Content-Type", "application/json");
            builder.method(metodo, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.method(metodo, HttpRequest.BodyPublishers.noBody());
        }
        HttpResponse<String> respuesta = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        JsonNode json = respuesta.body().isBlank() ? null : JSON.readTree(respuesta.body());
        return new Resp(respuesta.statusCode(), respuesta.body(), json);
    }

    private HttpResponse<String> preflight(String origen, String metodo, String headers)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url("/api/partida")))
                .header("Origin", origen)
                .header("Access-Control-Request-Method", metodo)
                .header("Access-Control-Request-Headers", headers)
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private Resp registrar(UUID jugador, String apodo) throws IOException, InterruptedException {
        return request("POST", "/api/jugadores", jugador.toString(), JSON.writeValueAsString(new Apodo(apodo)));
    }

    private Resp iniciar(UUID jugador, String enemigoId) throws IOException, InterruptedException {
        return request("POST", "/api/combates", jugador.toString(), "{\"enemigoId\":\"" + enemigoId + "\"}");
    }

    /** Lanza como el navegador: con la ronda del combate que muestra {@code partida}, la que el jugador tenía. */
    private Resp lanzar(UUID jugador, JsonNode partida, String hechizoId) throws IOException, InterruptedException {
        return lanzarEnLaRonda(jugador, partida.get("combate").get("ronda").asInt(), hechizoId);
    }

    private Resp lanzarEnLaRonda(UUID jugador, int ronda, String hechizoId) throws IOException, InterruptedException {
        return request("POST", "/api/combates/actual/hechizos", jugador.toString(),
                "{\"ronda\":" + ronda + ",\"hechizoId\":\"" + hechizoId + "\"}");
    }

    private Resp bajar(UUID jugador) throws IOException, InterruptedException {
        return request("POST", "/api/partida/bajar", jugador.toString(), null);
    }

    private record Apodo(String apodo) {}

    /** Inicia el combate contra el enemigo y lo gana lanzando solo críticos. */
    private void ganar(UUID jugador, String enemigoId) throws IOException, InterruptedException {
        JsonNode partida = lanzarCriticosMientrasSigaEnCurso(jugador, iniciar(jugador, enemigoId).json);
        assertThat(partida.get("combate").get("estado").asText()).isEqualTo("GANADO");
    }

    /** Lanza el crítico de cada situación hasta que el combate deja de estar EN_CURSO; devuelve la partida final. */
    private JsonNode lanzarCriticosMientrasSigaEnCurso(UUID jugador, JsonNode partida)
            throws IOException, InterruptedException {
        List<Integer> guardia = new ArrayList<>();
        while ("EN_CURSO".equals(partida.get("combate").get("estado").asText())) {
            assertThat(guardia.size()).isLessThan(20);
            guardia.add(1);
            partida = lanzar(jugador, partida, hechizoCritico(partida)).json.get("partida");
        }
        return partida;
    }

    /** Vence los calabozos 1 a 5, bajando después de cada boss, y a los menores del 6: queda frente a El Monolito. */
    private void llegarAlMonolito(UUID jugador) throws IOException, InterruptedException {
        int total = CONTENIDO.cantidad();
        for (int numero = 1; numero <= total; numero++) {
            for (Enemigo enemigo : CONTENIDO.buscar(numero).enemigos()) {
                if (enemigo.tipo() != TipoEnemigo.BOSS_FINAL) {
                    ganar(jugador, enemigo.id());
                }
            }
            if (numero < total) {
                Resp bajada = bajar(jugador);
                assertThat(bajada.status).as(bajada.body).isEqualTo(200);
                assertThat(bajada.json.get("calabozo").get("numero").asInt()).isEqualTo(numero + 1);
                assertThat(bajada.json.get("terminada").asBoolean()).isFalse();
                assertSinRepoUrl(bajada.json);
            }
        }
    }

    /** Inicia El Monolito y lo pelea con críticos hasta el final de la fase común, donde espera la elección. */
    private JsonNode pelearHastaElegirCamino(UUID jugador) throws IOException, InterruptedException {
        Resp inicio = iniciar(jugador, MONOLITO);
        assertThat(inicio.status).as(inicio.body).isEqualTo(200);
        JsonNode partida = lanzarCriticosMientrasSigaEnCurso(jugador, inicio.json);
        JsonNode combate = partida.get("combate");
        assertThat(combate.get("estado").asText()).isEqualTo("ESPERANDO_CAMINO");
        assertThat(combate.get("vidaEnemigo").asInt()).isEqualTo(6);
        assertThat(combate.get("situacion") == null || combate.get("situacion").isNull()).isTrue();
        return partida;
    }

    /** Elige el camino, comprueba que las situaciones pasan a ser las de ese camino y gana el combate. */
    private JsonNode vencerPorElCamino(UUID jugador, Camino camino) throws IOException, InterruptedException {
        Resp eleccion = request("POST", "/api/combates/actual/camino", jugador.toString(),
                "{\"camino\":\"" + camino.name() + "\"}");
        assertThat(eleccion.status).as(eleccion.body).isEqualTo(200);
        JsonNode combate = eleccion.json.get("combate");
        assertThat(combate.get("estado").asText()).isEqualTo("EN_CURSO");
        assertThat(combate.get("vidaEnemigo").asInt()).isEqualTo(6);
        assertThat(combate.path("situacion").isObject()).as(combate.toString()).isTrue();
        assertThat(situacionDe(eleccion.json).camino()).isEqualTo(camino);
        // Elegir solo vale mientras el combate espera el camino: reenviar la elección es un 409 y no cambia nada.
        assertError(request("POST", "/api/combates/actual/camino", jugador.toString(),
                "{\"camino\":\"" + camino.name() + "\"}"), 409, "regla_violada");
        assertThat(get("/api/partida", jugador.toString()).json).isEqualTo(eleccion.json);

        JsonNode partida = lanzarCriticosMientrasSigaEnCurso(jugador, eleccion.json);
        assertThat(partida.get("combate").get("estado").asText()).isEqualTo("GANADO");
        return partida;
    }

    /** Mientras la partida no terminó, la URL del repositorio no viaja: ni con valor ni con un texto vacío. */
    private static void assertSinRepoUrl(JsonNode partida) {
        assertThat(partida.get("repoUrl") == null || partida.get("repoUrl").isNull()).as(partida.toString()).isTrue();
    }

    /** La situación del contenido que corresponde al código que muestra la partida, en el calabozo en el que está. */
    private Situacion situacionDe(JsonNode partida) {
        JsonNode combate = partida.get("combate");
        Calabozo calabozo = CONTENIDO.buscar(partida.get("calabozo").get("numero").asInt());
        Enemigo enemigo = calabozo.enemigo(combate.get("enemigoId").asText());
        String codigo = combate.get("situacion").get("codigo").asText();
        Situacion situacion = enemigo.situaciones().stream()
                .filter(s -> s.codigo().equals(codigo))
                .findFirst().orElseThrow();
        List<String> idsEnLaRed = combate.get("situacion").get("hechizos").valueStream()
                .map(h -> h.get("id").asText()).toList();
        assertThat(idsEnLaRed).containsExactlyInAnyOrderElementsOf(
                situacion.hechizos().stream().map(Hechizo::id).toList());
        return situacion;
    }

    private String hechizoCritico(JsonNode partida) {
        return hechizoConEfectividad(partida, Efectividad.CRITICO).id();
    }

    private Hechizo hechizoConEfectividad(JsonNode partida, Efectividad efectividad) {
        return situacionDe(partida).hechizos().stream()
                .filter(h -> h.efectividad() == efectividad)
                .findFirst().orElseThrow();
    }

    /** Todo error tiene exactamente la forma {"error", "mensaje"} y el código y el estado esperados. */
    private static void assertError(Resp respuesta, int estado, String codigo) {
        assertThat(respuesta.status).as(respuesta.body).isEqualTo(estado);
        assertThat(respuesta.json.propertyNames()).containsExactlyInAnyOrder("error", "mensaje");
        assertThat(respuesta.json.get("error").asText()).isEqualTo(codigo);
        assertThat(respuesta.json.get("mensaje").asText()).isNotBlank();
    }
}
