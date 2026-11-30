package com.cleanarchgame.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.cleanarchgame.adapters.contenido.CalabozoYamlRepository;
import com.cleanarchgame.application.port.RegistroDeRondas;
import com.cleanarchgame.application.port.SesionRepository;
import com.cleanarchgame.domain.Calabozo;
import com.cleanarchgame.domain.Efectividad;
import com.cleanarchgame.domain.Enemigo;
import com.cleanarchgame.domain.Hechizo;
import com.cleanarchgame.domain.Situacion;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cuentas, sesiones, estadísticas y las rutas del administrador, por HTTP real contra Postgres real. Hay un
 * administrador configurado. Todos los tests comparten la base: cada uno registra sus propios apodos.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "juego.admin.apodo=" + CuentasApiTest.ADMIN,
        "juego.admin.contrasena=" + CuentasApiTest.CLAVE_DEL_ADMIN })
@Testcontainers
class CuentasApiTest {

    static final String ADMIN = "jefa";
    static final String CLAVE_DEL_ADMIN = "una-clave-larga-123";

    private static final String CLAVE = "una-clave-segura";
    private static final String OTRA_CLAVE = "otra-clave-segura";
    private static final String SLIME = "c1-slime-sql";
    private static final String APODO_EN_USO = "Ese apodo ya está en uso. Probá con otro.";
    private static final String LOGGER_DEL_HANDLER = "com.cleanarchgame.adapters.web.GlobalExceptionHandler";

    /** Lo que el test sabe del contenido, leído del YAML y no de la API. */
    private static final CalabozoYamlRepository CONTENIDO = new CalabozoYamlRepository();

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @LocalServerPort
    int puerto;

    @Autowired
    JdbcTemplate jdbc;

    /**
     * Spies que dejan provocar fallos reales en medio de un caso de uso; sin stubs se comportan como los reales. Quedan
     * detrás del proxy transaccional de cada repository: los stubs se preparan sobre {@link #spyDe}.
     */
    @MockitoSpyBean
    RegistroDeRondas rondas;

    @MockitoSpyBean
    SesionRepository sesiones;

    // ---------------------------------------------------------------- registrarse, entrar y salir

    @Test
    void registrar_entrar_desde_otro_dispositivo_y_seguir_la_misma_partida() throws Exception {
        String apodo = apodoUnico();
        String enLaCompu = registrar(apodo);
        Resp enCombate = iniciar(enLaCompu, SLIME);
        assertThat(enCombate.status).as(enCombate.body).isEqualTo(200);

        Resp login = entrar(apodo, CLAVE);

        assertThat(login.status).as(login.body).isEqualTo(200);
        assertThat(login.json.get("rol").asText()).isEqualTo("JUGADOR");
        String enElCelular = login.json.get("token").asText();
        assertThat(enElCelular).isNotEqualTo(enLaCompu);
        assertThat(login.json.get("partida")).isEqualTo(enCombate.json);
        assertThat(get("/api/partida", enElCelular).json).isEqualTo(enCombate.json);
        // Las dos sesiones quedan abiertas: lo que se juega en una se ve en la otra.
        Resp ronda = lanzar(enElCelular, enCombate.json, critico(enCombate.json));
        assertThat(ronda.status).isEqualTo(200);
        assertThat(get("/api/partida", enLaCompu).json).isEqualTo(ronda.json.get("partida"));
    }

    @Test
    void entrar_con_espacios_y_otra_capitalizacion_devuelve_la_misma_partida() throws Exception {
        String apodo = apodoUnico();
        JsonNode partida = iniciar(registrar(apodo), SLIME).json;

        Resp login = entrar("  " + apodo.toUpperCase(Locale.ROOT) + " ", CLAVE);

        assertThat(login.status).as(login.body).isEqualTo(200);
        assertThat(login.json.get("partida")).isEqualTo(partida);
        assertThat(login.json.get("partida").get("apodo").asText()).isEqualTo(apodo);
    }

    @Test
    void cerrar_sesion_invalida_ese_token_y_no_el_otro() throws Exception {
        String apodo = apodoUnico();
        String uno = registrar(apodo);
        String otro = token(entrar(apodo, CLAVE));

        Resp cierre = request("DELETE", "/api/sesiones/actual", uno, null);

        assertThat(cierre.status).isEqualTo(204);
        assertThat(cierre.body).isEmpty();
        assertSinSesion(get("/api/partida", uno));
        assertThat(get("/api/partida", otro).status).isEqualTo(200);
    }

    @Test
    void cerrar_sesion_sin_token_204() throws Exception {
        String token = registrar(apodoUnico());

        // Salir es idempotente: sin token o con uno que no existe no hay nada que cerrar, y no es un error.
        assertThat(request("DELETE", "/api/sesiones/actual", null, null).status).isEqualTo(204);
        assertThat(conAuthorization("DELETE", "/api/sesiones/actual", "Bearer inventado", null).status)
                .isEqualTo(204);
        assertThat(conAuthorization("DELETE", "/api/sesiones/actual", "Basic " + token, null).status).isEqualTo(204);
        assertThat(get("/api/partida", token).status).isEqualTo(200);

        // Cerrar dos veces la misma sesión: la segunda ya no encuentra nada.
        assertThat(request("DELETE", "/api/sesiones/actual", token, null).status).isEqualTo(204);
        assertThat(request("DELETE", "/api/sesiones/actual", token, null).status).isEqualTo(204);
        assertSinSesion(get("/api/partida", token));
    }

    @Test
    void la_respuesta_de_registro_y_login_nunca_trae_la_contrasena_ni_el_hash() throws Exception {
        String apodo = apodoUnico();
        String clave = "clave-secreta-" + UUID.randomUUID().toString().substring(0, 8);

        Resp registro = registrarCon(apodo, clave);
        Resp login = entrar(apodo, clave);
        Resp admin = entrar(ADMIN, CLAVE_DEL_ADMIN);

        String hash = jdbc.queryForObject("select hash_contrasena from cuenta where apodo_normalizado = ?",
                String.class, apodo.toLowerCase(Locale.ROOT));
        for (Resp respuesta : List.of(registro, login, admin)) {
            assertThat(respuesta.status).as(respuesta.body).isEqualTo(200);
            assertThat(respuesta.json.propertyNames()).containsExactlyInAnyOrder("token", "rol", "partida");
            assertThat(respuesta.body).doesNotContain(clave, CLAVE_DEL_ADMIN, hash, "$2a$", "$2b$", "$2y$",
                    "contrasena");
        }
        assertThat(admin.json.get("rol").asText()).isEqualTo("ADMIN");
        assertThat(admin.json.get("partida").isNull()).isTrue();
        // Del token solo se guarda el hash: el token mismo no está en la base.
        assertThat(jdbc.queryForObject("select count(*) from sesion where hash_token in (?, ?)", Integer.class,
                token(registro), token(login))).isZero();
    }

    @Test
    void login_fallido_es_401_credenciales_invalidas_igual_para_apodo_inexistente_y_clave_mala() throws Exception {
        String apodo = apodoUnico();
        registrar(apodo);

        Resp claveMala = entrar(apodo, OTRA_CLAVE);
        Resp apodoInexistente = entrar(apodoUnico(), CLAVE);

        assertError(claveMala, 401, "credenciales_invalidas");
        assertThat(claveMala.json.get("mensaje").asText()).isEqualTo("Apodo o contraseña incorrectos");
        assertThat(apodoInexistente.status).isEqualTo(401);
        assertThat(apodoInexistente.body).isEqualTo(claveMala.body);
    }

    @Test
    void once_intentos_fallidos_para_un_apodo_dan_429_con_retry_after_y_no_afectan_a_otro_apodo() throws Exception {
        String apodo = apodoUnico();
        String otro = apodoUnico();
        registrar(apodo);
        registrar(otro);

        for (int i = 0; i < 10; i++) {
            assertError(entrar(apodo, OTRA_CLAVE), 401, "credenciales_invalidas");
        }
        Resp onceavo = entrar(apodo, OTRA_CLAVE);

        assertError(onceavo, 429, "demasiados_pedidos");
        assertThat(onceavo.json.get("mensaje").asText())
                .isEqualTo("Demasiados intentos para ese apodo. Esperá un rato y volvé a probar.");
        // 10 cada 15 minutos: uno cada 90 segundos.
        assertThat(onceavo.headers.firstValue("Retry-After")).contains("90");
        // El límite es del apodo, se escriba como se escriba, y ya no deja probar ni con la contraseña buena.
        assertThat(entrar(apodo, CLAVE).status).isEqualTo(429);
        assertThat(entrar(" " + apodo.toUpperCase(Locale.ROOT), CLAVE).status).isEqualTo(429);
        // Otro apodo, desde la misma conexión, no se entera.
        assertError(entrar(otro, OTRA_CLAVE), 401, "credenciales_invalidas");
        assertThat(entrar(otro, CLAVE).status).isEqualTo(200);
    }

    @Test
    void veinte_intentos_fallidos_en_paralelo_para_un_apodo_dejan_pasar_como_mucho_diez() throws Exception {
        String apodo = apodoUnico();
        registrar(apodo);
        int intentos = 20;
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(intentos);
        List<Resp> respuestas = new ArrayList<>();
        try {
            List<Future<Resp>> enCurso = new ArrayList<>();
            for (int i = 0; i < intentos; i++) {
                enCurso.add(hilos.submit(() -> {
                    largada.await();
                    return entrar(apodo, OTRA_CLAVE);
                }));
            }
            largada.countDown();
            for (Future<Resp> intento : enCurso) {
                respuestas.add(intento.get(30, TimeUnit.SECONDS));
            }
        } finally {
            hilos.shutdownNow();
        }

        // Todos llegan antes de que alguno termine de probar la contraseña: aun así, solo diez llegan a probarla.
        long probados = respuestas.stream().filter(r -> r.status == 401).count();
        long frenados = respuestas.stream().filter(r -> r.status == 429).count();
        assertThat(probados).isLessThanOrEqualTo(10);
        assertThat(probados + frenados).isEqualTo(intentos);
    }

    @Test
    void un_login_exitoso_no_gasta_intentos() throws Exception {
        String apodo = apodoUnico();
        registrar(apodo);

        for (int i = 0; i < 15; i++) {
            assertThat(entrar(apodo, CLAVE).status).as("login %d", i + 1).isEqualTo(200);
        }
        assertError(entrar(apodo, OTRA_CLAVE), 401, "credenciales_invalidas");
    }

    @Test
    void el_apodo_del_admin_no_se_bloquea_por_intentos_fallidos() throws Exception {
        for (int i = 0; i < 15; i++) {
            assertError(entrar(ADMIN, "no-es-la-clave-" + i), 401, "credenciales_invalidas");
        }

        Resp admin = entrar(" JEFA ", CLAVE_DEL_ADMIN);

        assertThat(admin.status).as(admin.body).isEqualTo(200);
        assertThat(admin.json.get("rol").asText()).isEqualTo("ADMIN");
    }

    @Test
    void faltan_campos_o_son_demasiado_largos_400() throws Exception {
        String largo = "x".repeat(101);
        for (String ruta : List.of("/api/jugadores", "/api/sesiones")) {
            assertDatosInvalidos(request("POST", ruta, null, "{\"contrasena\":\"" + CLAVE + "\"}"),
                    "Falta el campo apodo");
            assertDatosInvalidos(request("POST", ruta, null, "{\"apodo\":\"" + apodoUnico() + "\"}"),
                    "Falta el campo contrasena");
            Resp apodoLargo = request("POST", ruta, null, credenciales(largo, CLAVE));
            assertDatosInvalidos(apodoLargo, "El campo apodo es demasiado largo");
            assertThat(apodoLargo.body).doesNotContain(largo);
            assertDatosInvalidos(request("POST", ruta, null, credenciales(apodoUnico(), largo)),
                    "El campo contrasena es demasiado largo");
        }
        String admin = entrarComoAdmin();
        String id = idDe(registrarYDevolverApodo()).toString();
        assertDatosInvalidos(request("POST", "/api/admin/jugadores/" + id + "/contrasena", admin, "{}"),
                "Falta el campo contrasena");
        assertDatosInvalidos(request("POST", "/api/admin/jugadores/" + id + "/contrasena", admin,
                contrasena(largo)), "El campo contrasena es demasiado largo");
    }

    @Test
    void un_token_vencido_es_401() throws Exception {
        String apodo = apodoUnico();
        String token = registrar(apodo);
        assertThat(get("/api/partida", token).status).isEqualTo(200);

        jdbc.update("update sesion set vence_en = now() - interval '1 second' where jugador_id = ?", idDe(apodo));

        assertSinSesion(get("/api/partida", token));
    }

    @Test
    void nadie_puede_registrar_el_apodo_del_admin_400() throws Exception {
        for (String apodo : List.of(ADMIN, " JEFA ", "Jefa")) {
            Resp respuesta = registrarCon(apodo, CLAVE);
            assertDatosInvalidos(respuesta, APODO_EN_USO);
        }
        assertThat(cuentasCon(ADMIN)).isZero();
    }

    @Test
    void registro_que_falla_a_mitad_no_deja_cuenta_ni_partida() throws Exception {
        String apodo = apodoUnico();
        // La cuenta y la partida ya se guardaron (sin confirmar) cuando falla la sesión.
        doThrow(new IllegalStateException("no se pudo guardar la sesión")).when(spyDe(sesiones)).guardar(any());

        Resp registro = conElLogDelHandlerCapturado(() -> registrarCon(apodo, CLAVE));

        assertError(registro, 500, "error_interno");
        assertThat(cuentasCon(apodo)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from partida where apodo = ?", Integer.class, apodo))
                .isZero();
    }

    @Test
    void un_apodo_que_crece_al_normalizar_es_400_por_largo_y_no_por_estar_en_uso() throws Exception {
        // Veinte İ son veinte caracteres, pero en minúscula, como se guarda el apodo para comparar, son cuarenta.
        String apodo = "İ".repeat(20);

        Resp registro = registrarCon(apodo, CLAVE);

        assertDatosInvalidos(registro, "El apodo debe tener entre 1 y 20 caracteres");
        assertThat(jdbc.queryForObject("select count(*) from cuenta where apodo = ?", Integer.class, apodo)).isZero();
    }

    @Test
    void un_apodo_con_un_espacio_de_ancho_cero_es_400_y_no_crea_la_cuenta() throws Exception {
        // Se vería igual que el apodo sin ese carácter: dos jugadores indistinguibles para el admin.
        String visible = apodoUnico();
        String invisible = visible.substring(0, 2) + "\u200B" + visible.substring(2);

        Resp registro = registrarCon(invisible, CLAVE);

        assertDatosInvalidos(registro, "El apodo tiene caracteres que no se pueden usar");
        assertThat(jdbc.queryForObject("select count(*) from cuenta where apodo = ? or apodo_normalizado = ?",
                Integer.class, invisible, visible.toLowerCase(Locale.ROOT))).isZero();
        // Para entrar no es un dato inválido: es un apodo que no existe.
        assertError(entrar(invisible, CLAVE), 401, "credenciales_invalidas");
    }

    @Test
    void otra_falla_de_integridad_en_el_registro_no_se_disfraza_de_apodo_en_uso() throws Exception {
        // La cuenta y la partida ya se guardaron (sin confirmar) cuando falla la sesión, con una violación que no es
        // la del apodo: una unicidad de otra restricción, y una que ni siquiera es de unicidad.
        List<DataIntegrityViolationException> fallas = List.of(
                violacion("23505", "sesion_pkey"),
                violacion("23502", null));
        for (DataIntegrityViolationException falla : fallas) {
            String apodo = apodoUnico();
            doThrow(falla).when(spyDe(sesiones)).guardar(any());

            Resp registro = registrarCon(apodo, CLAVE);

            // Le llega al handler de siempre, como cualquier otra violación de integridad.
            assertError(registro, 409, "conflicto");
            assertThat(registro.json.get("mensaje").asText()).isNotEqualTo(APODO_EN_USO);
            assertThat(cuentasCon(apodo)).isZero();
        }
    }

    // ---------------------------------------------------------------- estadísticas y rondas

    @Test
    void las_estadisticas_cuentan_lo_jugado() throws Exception {
        String apodo = apodoUnico();
        String token = registrar(apodo);
        JsonNode partida = iniciar(token, SLIME).json;
        // Un error, un parcial y un crítico, en el orden que deje el contenido: un error repite la situación, y no
        // todas las situaciones tienen un parcial.
        List<Efectividad> faltan =
                new ArrayList<>(List.of(Efectividad.ERROR, Efectividad.PARCIAL, Efectividad.CRITICO));
        while (!faltan.isEmpty()) {
            Situacion situacion = situacionDe(partida);
            Efectividad efectividad = faltan.stream()
                    .filter(e -> situacion.hechizos().stream().anyMatch(h -> h.efectividad() == e))
                    .findFirst().orElseThrow(() -> new AssertionError("La situación " + situacion.id()
                            + " no tiene ninguno de " + faltan));
            Resp ronda = lanzar(token, partida, hechizoCon(situacion, efectividad).id());
            assertThat(ronda.json.get("efectividad").asText()).isEqualTo(efectividad.name());
            faltan.remove(efectividad);
            partida = ronda.json.get("partida");
        }

        Resp estadisticas = get("/api/partida/estadisticas", token);

        assertThat(estadisticas.status).as(estadisticas.body).isEqualTo(200);
        assertThat(estadisticas.json.get("apodo").asText()).isEqualTo(apodo);
        assertThat(estadisticas.json.get("calabozoActual").asInt()).isEqualTo(1);
        JsonNode total = estadisticas.json.get("total");
        assertConteo(total, 3, 1, 1, 1);
        assertThat(total.get("porcentajeDeCriticos").asInt()).isEqualTo(33);
        JsonNode porCalabozo = estadisticas.json.get("porCalabozo");
        assertThat(porCalabozo).hasSize(CONTENIDO.cantidad());
        assertThat(porCalabozo.get(0)).isEqualTo(total);
        for (int i = 1; i < porCalabozo.size(); i++) {
            assertConteo(porCalabozo.get(i), 0, 0, 0, 0);
        }
        assertThat(estadisticas.json.get("combatesPerdidos").asInt()).isZero();
        assertThat(estadisticas.json.get("primeraJugada").isNull()).isFalse();
        assertThat(estadisticas.json.get("ultimaJugada").isNull()).isFalse();
    }

    @Test
    void un_lanzamiento_repetido_409_no_suma_a_las_estadisticas() throws Exception {
        String token = registrar(apodoUnico());
        JsonNode inicio = iniciar(token, SLIME).json;
        String critico = critico(inicio);
        assertThat(lanzar(token, inicio, critico).status).isEqualTo(200);

        assertError(lanzar(token, inicio, critico), 409, "regla_violada");

        assertThat(get("/api/partida/estadisticas", token).json.get("total").get("lanzados").asInt()).isEqualTo(1);
    }

    @Test
    void si_falla_el_registro_de_la_ronda_la_partida_no_cambia() throws Exception {
        String token = registrar(apodoUnico());
        JsonNode antes = iniciar(token, SLIME).json;
        // La partida ya se guardó (sin confirmar) cuando falla el registro de la ronda.
        doThrow(new IllegalStateException("el registro de rondas no anda")).when(spyDe(rondas)).anotar(any());

        Resp ronda = conElLogDelHandlerCapturado(() -> lanzar(token, antes, critico(antes)));

        assertError(ronda, 500, "error_interno");
        JsonNode despues = get("/api/partida", token).json;
        assertThat(despues.get("combate").get("ronda")).isEqualTo(antes.get("combate").get("ronda"));
        assertThat(despues.get("combate").get("vidaEnemigo")).isEqualTo(antes.get("combate").get("vidaEnemigo"));
        assertThat(despues).isEqualTo(antes);
    }

    @Test
    void dos_dispositivos_lanzan_la_misma_ronda_uno_gana_y_se_registra_una_sola_vez() throws Exception {
        String apodo = apodoUnico();
        String compu = registrar(apodo);
        String celular = token(entrar(apodo, CLAVE));
        JsonNode partida = iniciar(compu, SLIME).json;
        int ronda = partida.get("combate").get("ronda").asInt();
        String critico = critico(partida);
        // Los dos lanzamientos ya guardaron la partida (sin confirmar) cuando van a anotar la ronda: ninguno vio al
        // otro, y los dos la anotan.
        CyclicBarrier ambosLanzaron = new CyclicBarrier(2);
        doAnswer(invocacion -> {
            ambosLanzaron.await(10, TimeUnit.SECONDS);
            return invocacion.callRealMethod();
        }).when(spyDe(rondas)).anotar(any());

        ExecutorService hilos = Executors.newFixedThreadPool(2);
        List<Resp> respuestas;
        try {
            Future<Resp> desdeLaCompu = hilos.submit(() -> lanzarEnLaRonda(compu, ronda, critico));
            Future<Resp> desdeElCelular = hilos.submit(() -> lanzarEnLaRonda(celular, ronda, critico));
            respuestas = List.of(desdeLaCompu.get(30, TimeUnit.SECONDS), desdeElCelular.get(30, TimeUnit.SECONDS));
        } finally {
            hilos.shutdownNow();
        }

        assertThat(ambosLanzaron.isBroken()).isFalse();
        assertThat(respuestas).extracting(Resp::status).containsExactlyInAnyOrder(200, 409);
        Resp ganador = respuestas.stream().filter(r -> r.status == 200).findFirst().orElseThrow();
        Resp perdedor = respuestas.stream().filter(r -> r.status == 409).findFirst().orElseThrow();
        assertError(perdedor, 409, "conflicto");
        assertThat(jdbc.queryForObject("select count(*) from ronda_jugada where jugador_id = ? and ronda = ?",
                Integer.class, idDe(apodo), ronda)).isEqualTo(1);
        assertThat(get("/api/partida", celular).json).isEqualTo(ganador.json.get("partida"));
        assertThat(get("/api/partida/estadisticas", compu).json.get("total").get("lanzados").asInt()).isEqualTo(1);
    }

    // ---------------------------------------------------------------- quién entra a qué ruta

    @Test
    void sin_token_las_rutas_de_admin_son_401() throws Exception {
        for (String authorization : Arrays.asList(null, "Bearer inventado", "Bearer ")) {
            for (Resp respuesta : rutasDelAdminCon(authorization, UUID.randomUUID())) {
                assertSinSesion(respuesta);
            }
        }
    }

    @Test
    void un_jugador_no_entra_a_las_rutas_de_admin_403() throws Exception {
        String apodo = apodoUnico();
        String jugador = registrar(apodo);

        // Ni siquiera sobre su propia cuenta.
        for (Resp respuesta : rutasDelAdminCon("Bearer " + jugador, idDe(apodo))) {
            assertProhibido(respuesta);
        }
        assertThat(entrar(apodo, CLAVE).status).isEqualTo(200);
    }

    @Test
    void el_admin_no_tiene_partida_403() throws Exception {
        assertProhibido(get("/api/partida", entrarComoAdmin()));
    }

    @Test
    void admin_en_ruta_de_jugador_403() throws Exception {
        String admin = entrarComoAdmin();
        for (Resp respuesta : rutasDelJugadorCon("Bearer " + admin)) {
            assertProhibido(respuesta);
        }
    }

    // ---------------------------------------------------------------- rutas del administrador

    @Test
    void el_admin_busca_por_apodo_ve_estadisticas_y_reinicia_la_contrasena() throws Exception {
        String sufijo = UUID.randomUUID().toString().substring(0, 8);
        String apodo = "Bru-" + sufijo;
        String jugador = registrar(apodo);
        JsonNode inicio = iniciar(jugador, SLIME).json;
        JsonNode partida = lanzar(jugador, inicio, critico(inicio)).json.get("partida");
        String admin = entrarComoAdmin();

        // Un pedazo del apodo, sin distinguir mayúsculas.
        Resp busqueda = get("/api/admin/jugadores?buscar=" + sufijo.toUpperCase(Locale.ROOT), admin);

        assertThat(busqueda.status).as(busqueda.body).isEqualTo(200);
        assertThat(busqueda.json.get("pagina").asInt()).isZero();
        assertThat(busqueda.json.get("haySiguiente").asBoolean()).isFalse();
        assertThat(busqueda.json.get("jugadores")).hasSize(1);
        JsonNode fila = busqueda.json.get("jugadores").get(0);
        assertThat(fila.get("apodo").asText()).isEqualTo(apodo);
        assertThat(fila.get("porcentajeDeCriticos").asInt()).isEqualTo(100);
        String id = fila.get("id").asText();
        assertThat(id).isEqualTo(idDe(apodo).toString());

        // Ve las mismas estadísticas que ve el jugador.
        Resp estadisticas = get("/api/admin/jugadores/" + id + "/estadisticas", admin);
        assertThat(estadisticas.status).as(estadisticas.body).isEqualTo(200);
        assertThat(estadisticas.json).isEqualTo(get("/api/partida/estadisticas", jugador).json);

        // Una contraseña que no cumple las reglas no se guarda, y el jugador sigue adentro.
        assertError(request("POST", "/api/admin/jugadores/" + id + "/contrasena", admin, contrasena("corta")),
                400, "datos_invalidos");
        assertThat(get("/api/partida", jugador).status).isEqualTo(200);

        Resp reinicio = request("POST", "/api/admin/jugadores/" + id + "/contrasena", admin, contrasena(OTRA_CLAVE));

        assertThat(reinicio.status).as(reinicio.body).isEqualTo(204);
        assertThat(reinicio.body).isEmpty();
        assertSinSesion(get("/api/partida", jugador));
        assertError(entrar(apodo, CLAVE), 401, "credenciales_invalidas");
        Resp conLaNueva = entrar(apodo, OTRA_CLAVE);
        assertThat(conLaNueva.status).as(conLaNueva.body).isEqualTo(200);
        assertThat(conLaNueva.json.get("partida")).isEqualTo(partida);
    }

    @Test
    void id_que_no_es_uuid_400() throws Exception {
        String admin = entrarComoAdmin();
        // UUID.fromString acepta "1-2-3-4-5", pero no es un UUID canónico.
        for (String id : List.of("no-es-un-uuid", "1-2-3-4-5", "x".repeat(200))) {
            for (Resp respuesta : List.of(get("/api/admin/jugadores/" + id + "/estadisticas", admin),
                    request("POST", "/api/admin/jugadores/" + id + "/contrasena", admin, contrasena(OTRA_CLAVE)))) {
                assertDatosInvalidos(respuesta, "Ese jugador no existe");
            }
        }
    }

    @Test
    void jugador_inexistente_404() throws Exception {
        String admin = entrarComoAdmin();
        UUID nadie = UUID.randomUUID();

        assertError(get("/api/admin/jugadores/" + nadie + "/estadisticas", admin), 404, "no_encontrado");
        assertError(request("POST", "/api/admin/jugadores/" + nadie + "/contrasena", admin, contrasena(OTRA_CLAVE)),
                404, "no_encontrado");
    }

    @Test
    void pagina_no_numerica_o_negativa_es_la_primera() throws Exception {
        String admin = entrarComoAdmin();
        for (String pagina : List.of("", "?pagina=", "?pagina=abc", "?pagina=1.5", "?pagina=-3",
                "?pagina=-99999999999999999999")) {
            Resp respuesta = get("/api/admin/jugadores" + pagina, admin);
            assertThat(respuesta.status).as(pagina).isEqualTo(200);
            assertThat(respuesta.json.get("pagina").asInt()).as(pagina).isZero();
        }
        // Control: una página válida es esa página.
        assertThat(get("/api/admin/jugadores?pagina=2", admin).json.get("pagina").asInt()).isEqualTo(2);
    }

    @Test
    void pagina_enorme_400() throws Exception {
        String admin = entrarComoAdmin();
        for (String pagina : List.of("10001", "2147483648", "99999999999999999999")) {
            assertDatosInvalidos(get("/api/admin/jugadores?pagina=" + pagina, admin), "Esa página no existe");
        }
        Resp ultima = get("/api/admin/jugadores?pagina=10000", admin);
        assertThat(ultima.status).isEqualTo(200);
        assertThat(ultima.json.get("jugadores")).isEmpty();
    }

    @Test
    void buscar_de_mas_de_100_caracteres_400() throws Exception {
        String admin = entrarComoAdmin();
        String largo = "a".repeat(101);

        Resp respuesta = get("/api/admin/jugadores?buscar=" + largo, admin);

        assertDatosInvalidos(respuesta, "El campo buscar es demasiado largo");
        assertThat(respuesta.body).doesNotContain(largo);
        assertThat(get("/api/admin/jugadores?buscar=" + "a".repeat(100), admin).status).isEqualTo(200);
    }

    // ---------------------------------------------------------------- ayudas

    /** Una violación de integridad como la que traduce Spring de la base, con su SQLState y su restricción. */
    private static DataIntegrityViolationException violacion(String sqlState, String restriccion) {
        SQLException deLaBase = new SQLException("violación de " + restriccion, sqlState);
        return new DataIntegrityViolationException("violación de integridad",
                new ConstraintViolationException("violación de " + restriccion, deLaBase, restriccion));
    }

    /** El spy detrás del proxy de Spring: sobre el proxy, preparar un stub ya pediría la transacción que exige. */
    private static <T> T spyDe(T bean) {
        return AopTestUtils.getUltimateTargetObject(bean);
    }

    private record Resp(int status, String body, JsonNode json, HttpHeaders headers) {}

    private record Credenciales(String apodo, String contrasena) {}

    private record NuevaContrasena(String contrasena) {}

    /** Un pedido que puede fallar, para envolverlo en {@link #conElLogDelHandlerCapturado}. */
    private interface Pedido {

        Resp enviar() throws IOException, InterruptedException;
    }

    private String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    private Resp get(String ruta, String token) throws IOException, InterruptedException {
        return request("GET", ruta, token, null);
    }

    /** Un pedido como el del navegador: con el token, o sin {@code Authorization} si es null. */
    private Resp request(String metodo, String ruta, String token, String cuerpo)
            throws IOException, InterruptedException {
        return conAuthorization(metodo, ruta, token == null ? null : "Bearer " + token, cuerpo);
    }

    private Resp conAuthorization(String metodo, String ruta, String authorization, String cuerpo)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url(ruta)));
        if (authorization != null) {
            builder.header("Authorization", authorization);
        }
        if (cuerpo != null) {
            builder.header("Content-Type", "application/json");
            builder.method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo));
        } else {
            builder.method(metodo, HttpRequest.BodyPublishers.noBody());
        }
        HttpResponse<String> respuesta = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        JsonNode json = respuesta.body().isBlank() ? null : JSON.readTree(respuesta.body());
        return new Resp(respuesta.statusCode(), respuesta.body(), json, respuesta.headers());
    }

    /** Un apodo que ningún otro test usa: todos comparten la base, y un apodo no se puede repetir. */
    private static String apodoUnico() {
        return "Ana-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private static String credenciales(String apodo, String contrasena) {
        return JSON.writeValueAsString(new Credenciales(apodo, contrasena));
    }

    private static String contrasena(String contrasena) {
        return JSON.writeValueAsString(new NuevaContrasena(contrasena));
    }

    private Resp registrarCon(String apodo, String contrasena) throws IOException, InterruptedException {
        return request("POST", "/api/jugadores", null, credenciales(apodo, contrasena));
    }

    /** Registra al jugador con {@link #CLAVE} y devuelve el token de su sesión. */
    private String registrar(String apodo) throws IOException, InterruptedException {
        Resp registro = registrarCon(apodo, CLAVE);
        assertThat(registro.status).as(registro.body).isEqualTo(200);
        return token(registro);
    }

    private String registrarYDevolverApodo() throws IOException, InterruptedException {
        String apodo = apodoUnico();
        registrar(apodo);
        return apodo;
    }

    private Resp entrar(String apodo, String contrasena) throws IOException, InterruptedException {
        return request("POST", "/api/sesiones", null, credenciales(apodo, contrasena));
    }

    private String entrarComoAdmin() throws IOException, InterruptedException {
        Resp login = entrar(ADMIN, CLAVE_DEL_ADMIN);
        assertThat(login.status).as(login.body).isEqualTo(200);
        assertThat(login.json.get("rol").asText()).isEqualTo("ADMIN");
        return token(login);
    }

    private static String token(Resp sesion) {
        return sesion.json.get("token").asText();
    }

    private UUID idDe(String apodo) {
        return jdbc.queryForObject("select jugador_id from cuenta where apodo_normalizado = ?", UUID.class,
                apodo.toLowerCase(Locale.ROOT));
    }

    private int cuentasCon(String apodo) {
        return jdbc.queryForObject("select count(*) from cuenta where apodo_normalizado = ?", Integer.class,
                apodo.toLowerCase(Locale.ROOT));
    }

    private Resp iniciar(String token, String enemigoId) throws IOException, InterruptedException {
        return request("POST", "/api/combates", token, "{\"enemigoId\":\"" + enemigoId + "\"}");
    }

    /** Lanza como el navegador: con la ronda del combate que muestra {@code partida}, la que el jugador tenía. */
    private Resp lanzar(String token, JsonNode partida, String hechizoId) throws IOException, InterruptedException {
        return lanzarEnLaRonda(token, partida.get("combate").get("ronda").asInt(), hechizoId);
    }

    private Resp lanzarEnLaRonda(String token, int ronda, String hechizoId) throws IOException, InterruptedException {
        return request("POST", "/api/combates/actual/hechizos", token,
                "{\"ronda\":" + ronda + ",\"hechizoId\":\"" + hechizoId + "\"}");
    }

    /** Un pedido a cada ruta del jugador con ese {@code Authorization}, y con cuerpos válidos. */
    private List<Resp> rutasDelJugadorCon(String authorization) throws IOException, InterruptedException {
        return List.of(
                conAuthorization("GET", "/api/partida", authorization, null),
                conAuthorization("GET", "/api/partida/estadisticas", authorization, null),
                conAuthorization("POST", "/api/partida/bajar", authorization, null),
                conAuthorization("POST", "/api/combates", authorization, "{\"enemigoId\":\"" + SLIME + "\"}"),
                conAuthorization("POST", "/api/combates/actual/hechizos", authorization,
                        "{\"ronda\":0,\"hechizoId\":\"a\"}"),
                conAuthorization("POST", "/api/combates/actual/camino", authorization,
                        "{\"camino\":\"ESTRANGULAR\"}"));
    }

    /** Un pedido a cada ruta del admin con ese {@code Authorization}, sobre el jugador {@code id}. */
    private List<Resp> rutasDelAdminCon(String authorization, UUID id) throws IOException, InterruptedException {
        return List.of(
                conAuthorization("GET", "/api/admin/jugadores", authorization, null),
                conAuthorization("GET", "/api/admin/jugadores/" + id + "/estadisticas", authorization, null),
                conAuthorization("POST", "/api/admin/jugadores/" + id + "/contrasena", authorization,
                        contrasena(OTRA_CLAVE)));
    }

    /** La situación del contenido que corresponde al código que muestra la partida, en el calabozo en el que está. */
    private static Situacion situacionDe(JsonNode partida) {
        JsonNode combate = partida.get("combate");
        Calabozo calabozo = CONTENIDO.buscar(partida.get("calabozo").get("numero").asInt());
        Enemigo enemigo = calabozo.enemigo(combate.get("enemigoId").asText());
        String codigo = combate.get("situacion").get("codigo").asText();
        return enemigo.situaciones().stream()
                .filter(s -> s.codigo().equals(codigo))
                .findFirst().orElseThrow();
    }

    private static Hechizo hechizoCon(Situacion situacion, Efectividad efectividad) {
        return situacion.hechizos().stream()
                .filter(h -> h.efectividad() == efectividad)
                .findFirst().orElseThrow();
    }

    private static String critico(JsonNode partida) {
        return hechizoCon(situacionDe(partida), Efectividad.CRITICO).id();
    }

    /**
     * Manda un pedido que termina en un 500 provocado a propósito, con el log del handler capturado para que no
     * ensucie la salida, y comprueba que el error sí quedó en el log del servidor.
     */
    private static Resp conElLogDelHandlerCapturado(Pedido pedido) throws IOException, InterruptedException {
        Logger logger = (Logger) LoggerFactory.getLogger(LOGGER_DEL_HANDLER);
        ListAppender<ILoggingEvent> registro = new ListAppender<>();
        registro.start();
        logger.addAppender(registro);
        logger.setAdditive(false);
        try {
            Resp respuesta = pedido.enviar();
            assertThat(registro.list).anyMatch(e -> e.getThrowableProxy() != null);
            return respuesta;
        } finally {
            logger.detachAppender(registro);
            logger.setAdditive(true);
        }
    }

    private static void assertConteo(JsonNode conteo, int lanzados, int criticos, int parciales, int errores) {
        assertThat(conteo.get("lanzados").asInt()).isEqualTo(lanzados);
        assertThat(conteo.get("criticos").asInt()).isEqualTo(criticos);
        assertThat(conteo.get("parciales").asInt()).isEqualTo(parciales);
        assertThat(conteo.get("errores").asInt()).isEqualTo(errores);
    }

    private static void assertSinSesion(Resp respuesta) {
        assertError(respuesta, 401, "sin_sesion");
        assertThat(respuesta.json.get("mensaje").asText()).isEqualTo("Tu sesión terminó. Volvé a entrar.");
    }

    private static void assertProhibido(Resp respuesta) {
        assertError(respuesta, 403, "prohibido");
        assertThat(respuesta.json.get("mensaje").asText()).isEqualTo("No tenés permiso para esto.");
    }

    private static void assertDatosInvalidos(Resp respuesta, String mensaje) {
        assertError(respuesta, 400, "datos_invalidos");
        assertThat(respuesta.json.get("mensaje").asText()).isEqualTo(mensaje);
    }

    /** Todo error tiene exactamente la forma {"error", "mensaje"} y el código y el estado esperados. */
    private static void assertError(Resp respuesta, int estado, String codigo) {
        assertThat(respuesta.status).as(respuesta.body).isEqualTo(estado);
        assertThat(respuesta.json.propertyNames()).containsExactlyInAnyOrder("error", "mensaje");
        assertThat(respuesta.json.get("error").asText()).isEqualTo(codigo);
        assertThat(respuesta.json.get("mensaje").asText()).isNotBlank();
    }
}
