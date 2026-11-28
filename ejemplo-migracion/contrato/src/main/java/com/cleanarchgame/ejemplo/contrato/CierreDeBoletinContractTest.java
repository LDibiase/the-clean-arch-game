package com.cleanarchgame.ejemplo.contrato;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;

/**
 * El contrato del cierre de boletín: lo que la funcionalidad hace, visto desde afuera (la respuesta HTTP y lo que
 * queda en la base). antes/ y despues/ lo extienden sin agregar nada y los dos tienen que pasarlo: es la prueba de
 * que la migración no cambió el comportamiento. En un monolito real es un test de caracterización, y se escribe
 * contra el código viejo antes de tocarlo.
 *
 * <p>Cada caso arranca con los datos de ejemplo recién cargados ({@code datos/data.sql}). Sin el banner de Spring:
 * con {@code logback-test.xml}, la salida del build queda en avisos y errores.
 */
@SpringBootTest(properties = "spring.main.banner-mode=off")
@AutoConfigureMockMvc
@Sql("classpath:data.sql")
public abstract class CierreDeBoletinContractTest {

    private static final long SOFIA = 1;
    private static final long TOMAS = 2;
    private static final long VALENTINA = 3;
    private static final long MATEO = 4;
    private static final long INEXISTENTE = 99;
    private static final String PERIODO_INVALIDO = "El período tiene que ser 1, 2 o 3";
    private static final Pattern PROMEDIO = Pattern.compile("\"promedio\"\\s*:\\s*([^,}\\s]+)");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void cierra_y_calcula_promedios() throws Exception {
        String cuerpo = cuerpo(cerrar(SOFIA, 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alumno").value("Sofía Gómez"))
                .andExpect(jsonPath("$.periodo").value(1))
                .andExpect(materia(0, "Matemática", "7.00", "APROBADA"))
                .andExpect(materia(1, "Lengua", "4.50", "DESAPROBADA"))
                .andExpect(materia(2, "Ciencias Naturales", "9.50", "APROBADA"))
                .andReturn());

        assertThat(boletinesGuardados(SOFIA)).isEqualTo(1);
        assertThat(fechaDeCierreGuardada(SOFIA, 1)).isEqualTo(JsonPath.<String>read(cuerpo, "$.fechaCierre"));
        assertThat(materiasGuardadas(SOFIA, 1)).containsExactly(
                "Matemática 7.00 APROBADA", "Lengua 4.50 DESAPROBADA", "Ciencias Naturales 9.50 APROBADA");
    }

    @Test
    void no_cierra_si_falta_una_materia_409() throws Exception {
        cerrar(MATEO, 1)
                .andExpect(status().isConflict())
                .andExpect(error("faltan_notas", "Ciencias Naturales no tiene notas en el período 1"));
    }

    @Test
    void no_cierra_dos_veces_409() throws Exception {
        cerrar(SOFIA, 1).andExpect(status().isOk());

        cerrar(SOFIA, 1)
                .andExpect(status().isConflict())
                .andExpect(error("boletin_cerrado", "El boletín del período 1 ya está cerrado"));
        assertThat(boletinesGuardados(SOFIA)).isEqualTo(1);
        assertThat(materiasGuardadas(SOFIA, 1)).hasSize(3);
    }

    @Test
    void alumno_inexistente_404() throws Exception {
        cerrar(INEXISTENTE, 1)
                .andExpect(status().isNotFound())
                .andExpect(error("alumno_inexistente", "No existe el alumno 99"));
    }

    @Test
    void redondea_el_promedio_a_dos_decimales_con_la_mitad_hacia_arriba() throws Exception {
        cerrar(TOMAS, 1)
                .andExpect(status().isOk())
                .andExpect(materia(0, "Matemática", "7.33", "APROBADA"))           // 7, 7, 8 → 7.333...
                .andExpect(materia(1, "Lengua", "6.67", "APROBADA"))               // 6, 7, 7 → 6.666...
                .andExpect(materia(2, "Ciencias Naturales", "6.13", "APROBADA"));  // 6, 6, 6, 6.50 → 6.125
    }

    @Test
    void aprueba_con_6_y_no_con_5_99() throws Exception {
        cerrar(VALENTINA, 1)
                .andExpect(status().isOk())
                .andExpect(materia(0, "Matemática", "6.00", "APROBADA"))           // 5, 7
                .andExpect(materia(1, "Lengua", "5.99", "DESAPROBADA"));           // 5.98, 6
    }

    @Test
    void periodo_invalido_400() throws Exception {
        for (int periodo : new int[] {0, 4}) {
            cerrar(SOFIA, periodo)
                    .andExpect(status().isBadRequest())
                    .andExpect(error("periodo_invalido", PERIODO_INVALIDO));
        }
        // El período se revisa antes de buscar al alumno.
        cerrar(INEXISTENTE, 4).andExpect(status().isBadRequest());
        assertThat(boletinesGuardados(SOFIA)).isZero();
    }

    @Test
    void periodo_que_falta_o_no_es_un_numero_400() throws Exception {
        for (String periodo : new String[] {"uno", ""}) {
            cerrar(SOFIA, periodo)
                    .andExpect(status().isBadRequest())
                    .andExpect(error("periodo_invalido", PERIODO_INVALIDO));
        }
        mvc.perform(post("/boletines/{alumnoId}/cierre", SOFIA))
                .andExpect(status().isBadRequest())
                .andExpect(error("periodo_invalido", PERIODO_INVALIDO));
        assertThat(boletinesGuardados(SOFIA)).isZero();
    }

    @Test
    void el_periodo_3_tambien_se_cierra() throws Exception {
        cerrar(SOFIA, 3)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodo").value(3))
                .andExpect(materia(0, "Matemática", "8.50", "APROBADA"))
                .andExpect(materia(1, "Lengua", "6.00", "APROBADA"))
                .andExpect(materia(2, "Ciencias Naturales", "7.00", "APROBADA"));
    }

    @Test
    void tras_un_409_no_queda_nada_guardado() throws Exception {
        cerrar(MATEO, 1).andExpect(status().isConflict());
        assertThat(boletinesGuardados(MATEO)).isZero();
        assertThat(materiasGuardadas(MATEO, 1)).isEmpty();

        // Llega la nota que faltaba: el cierre pasa, porque el intento anterior no dejó nada a medias.
        jdbc.update("INSERT INTO nota (alumno_id, materia_id, periodo, valor) VALUES (?, 3, 1, 7)", MATEO);
        cerrar(MATEO, 1)
                .andExpect(status().isOk())
                .andExpect(materia(2, "Ciencias Naturales", "7.00", "APROBADA"));
    }

    @Test
    void si_algo_falla_a_mitad_del_cierre_no_queda_nada_guardado() {
        // Para ver que el cierre es todo o nada, algo tiene que fallar después de la primera escritura:
        // la base rechaza la fila de Ciencias Naturales, que se guarda después del boletín y de las otras materias.
        jdbc.execute("ALTER TABLE boletin_materia ADD CONSTRAINT rechaza_ciencias CHECK (materia_id <> 3)");
        try {
            assertThatThrownBy(() -> cerrar(SOFIA, 1)).hasStackTraceContaining("RECHAZA_CIENCIAS");
        } finally {
            jdbc.execute("ALTER TABLE boletin_materia DROP CONSTRAINT rechaza_ciencias");
        }

        assertThat(boletinesGuardados(SOFIA)).isZero();
        assertThat(materiasGuardadas(SOFIA, 1)).isEmpty();
    }

    @Test
    void la_respuesta_tiene_la_forma_acordada() throws Exception {
        LocalDate antesDeCerrar = LocalDate.now();
        String cuerpo = cuerpo(cerrar(SOFIA, 1).andExpect(status().isOk()).andReturn());
        LocalDate despuesDeCerrar = LocalDate.now();

        Map<String, Object> boletin = JsonPath.read(cuerpo, "$");
        assertThat(boletin).containsOnlyKeys("alumno", "periodo", "fechaCierre", "materias");
        assertThat(boletin.get("alumno")).isInstanceOf(String.class);
        assertThat(boletin.get("periodo")).isEqualTo(1);
        assertThat(LocalDate.parse((String) boletin.get("fechaCierre"))).isBetween(antesDeCerrar, despuesDeCerrar);

        List<Map<String, Object>> materias = JsonPath.read(cuerpo, "$.materias");
        assertThat(materias).extracting(m -> m.get("materia"))
                .containsExactly("Matemática", "Lengua", "Ciencias Naturales");
        assertThat(materias).allSatisfy(materia -> {
            assertThat(materia).containsOnlyKeys("materia", "promedio", "condicion");
            assertThat(materia.get("promedio")).isInstanceOf(Number.class);
            assertThat(materia.get("condicion")).isIn("APROBADA", "DESAPROBADA");
        });
    }

    @Test
    void cerrar_un_alumno_no_cierra_a_otro() throws Exception {
        cerrar(SOFIA, 1).andExpect(status().isOk());

        cerrar(TOMAS, 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alumno").value("Tomás Pereyra"));
        assertThat(boletinesGuardados(TOMAS)).isEqualTo(1);
    }

    @Test
    void cerrar_un_periodo_no_cierra_el_siguiente() throws Exception {
        cerrar(SOFIA, 1).andExpect(status().isOk());

        cerrar(SOFIA, 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.periodo").value(2))
                .andExpect(materia(0, "Matemática", "10.00", "APROBADA"))
                .andExpect(materia(1, "Lengua", "8.00", "APROBADA"))
                .andExpect(materia(2, "Ciencias Naturales", "7.00", "APROBADA"));
        assertThat(boletinesGuardados(SOFIA)).isEqualTo(2);
    }

    private ResultActions cerrar(long alumnoId, int periodo) throws Exception {
        return cerrar(alumnoId, String.valueOf(periodo));
    }

    private ResultActions cerrar(long alumnoId, String periodo) throws Exception {
        return mvc.perform(post("/boletines/{alumnoId}/cierre", alumnoId).param("periodo", periodo));
    }

    /**
     * Una materia del boletín, por posición. El promedio se compara con el texto del JSON, no con su valor: tiene
     * que llegar {@code 7.00}, no {@code 7} ni {@code 7.0}.
     */
    private static ResultMatcher materia(int posicion, String nombre, String promedio, String condicion) {
        String materia = "$.materias[" + posicion + "]";
        return resultado -> {
            jsonPath(materia + ".materia").value(nombre).match(resultado);
            jsonPath(materia + ".condicion").value(condicion).match(resultado);
            assertThat(PROMEDIO.matcher(cuerpo(resultado)).results().map(m -> m.group(1)).toList())
                    .as("el promedio de %s, tal como aparece en el JSON", nombre)
                    .element(posicion).isEqualTo(promedio);
        };
    }

    /** Todos los errores tienen la misma forma: {"error": "...", "mensaje": "..."}. */
    private static ResultMatcher error(String codigo, String mensaje) {
        return resultado -> {
            jsonPath("$", aMapWithSize(2)).match(resultado);
            jsonPath("$.error").value(codigo).match(resultado);
            jsonPath("$.mensaje").value(mensaje).match(resultado);
        };
    }

    private static String cuerpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private int boletinesGuardados(long alumnoId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM boletin WHERE alumno_id = ?", Integer.class, alumnoId);
    }

    /** La fecha de cierre guardada, como texto ISO ("2026-11-28"), para compararla con la del JSON. */
    private String fechaDeCierreGuardada(long alumnoId, int periodo) {
        return jdbc.queryForObject("SELECT fecha_cierre FROM boletin WHERE alumno_id = ? AND periodo = ?",
                LocalDate.class, alumnoId, periodo).toString();
    }

    /** Lo que quedó guardado de cada materia, como "Matemática 7.00 APROBADA", en el orden del curso. */
    private List<String> materiasGuardadas(long alumnoId, int periodo) {
        return jdbc.query("""
                SELECT m.nombre, bm.promedio, bm.condicion
                FROM boletin_materia bm JOIN materia m ON m.id = bm.materia_id
                WHERE bm.alumno_id = ? AND bm.periodo = ?
                ORDER BY m.id
                """,
                (fila, n) -> fila.getString(1) + " " + fila.getBigDecimal(2) + " " + fila.getString(3),
                alumnoId, periodo);
    }
}
