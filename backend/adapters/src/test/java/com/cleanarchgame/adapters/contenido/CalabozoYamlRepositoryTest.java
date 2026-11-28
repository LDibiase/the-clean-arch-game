package com.cleanarchgame.adapters.contenido;

import static com.cleanarchgame.domain.TipoEnemigo.BOSS;
import static com.cleanarchgame.domain.TipoEnemigo.BOSS_FINAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cleanarchgame.application.NoEncontradoException;
import com.cleanarchgame.domain.Enemigo;
import com.cleanarchgame.domain.TipoEnemigo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CalabozoYamlRepositoryTest {

    private static final String HECHIZOS =
            "{id: a, nombre: Bien, efectividad: CRITICO, explicacion: Correcto}, "
                    + "{id: b, nombre: Más o menos, efectividad: PARCIAL, explicacion: Casi}, "
                    + "{id: c, nombre: Mal, efectividad: ERROR, explicacion: Incorrecto}";

    @TempDir
    Path carpeta;

    @Test
    void carga_el_calabozo_1() {
        CalabozoYamlRepository repository = new CalabozoYamlRepository();

        assertThat(repository.buscar(1).boss().nombre()).isEqualTo("El Controller Obeso");
        assertThat(repository.cantidad()).isGreaterThanOrEqualTo(1);
        assertThatThrownBy(() -> repository.buscar(99)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void el_juego_tiene_6_calabozos_y_termina_en_el_monolito() {
        CalabozoYamlRepository repository = new CalabozoYamlRepository();

        assertThat(repository.cantidad()).isEqualTo(6);
        assertThat(repository.buscar(6).boss().tipo()).isEqualTo(BOSS_FINAL);
        assertThat(IntStream.rangeClosed(1, 6).mapToObj(numero -> repository.buscar(numero).boss().nombre()))
                .containsExactly("El Controller Obeso", "El Espectro Anémico", "El Service de Mil Cabezas",
                        "El Dragón de la Base de Datos", "El Golem del Framework", "El Monolito");
        List<String> enemigos = IntStream.rangeClosed(1, 6).boxed()
                .flatMap(numero -> repository.buscar(numero).enemigos().stream())
                .map(Enemigo::id)
                .toList();
        assertThat(enemigos).hasSize(18).doesNotHaveDuplicates();
    }

    @Test
    void los_numeros_fuera_de_rango_no_existen() throws IOException {
        escribir("calabozo-1.yaml", calabozo(1, BOSS));
        CalabozoYamlRepository repository = cargar();

        assertThatThrownBy(() -> repository.buscar(0)).isInstanceOf(NoEncontradoException.class);
        assertThatThrownBy(() -> repository.buscar(2)).isInstanceOf(NoEncontradoException.class);
    }

    @Test
    void ordena_por_numero_y_no_por_nombre_de_archivo() throws IOException {
        escribir("calabozo-dos.yaml", calabozo(2, BOSS));
        escribir("calabozo-uno.yaml", calabozo(1, BOSS));

        CalabozoYamlRepository repository = cargar();

        assertThat(repository.cantidad()).isEqualTo(2);
        assertThat(repository.buscar(1).numero()).isEqualTo(1);
        assertThat(repository.buscar(2).numero()).isEqualTo(2);
    }

    @Test
    void falla_si_no_encuentra_ningun_calabozo() {
        assertThatThrownBy(this::cargar)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ningún calabozo");
    }

    /** Los archivos se llaman calabozo-1.yaml, calabozo-2.yaml...; cada uno trae el número indicado. */
    @ParameterizedTest(name = "números {0}")
    @CsvSource({"1 3, calabozo-2.yaml", "2, calabozo-1.yaml", "1 1, calabozo-2.yaml"})
    void falla_si_los_numeros_no_son_consecutivos_desde_1_y_nombra_el_archivo(
            String numeros, String archivoQueSobra) throws IOException {
        int archivo = 0;
        for (String numero : numeros.split(" ")) {
            archivo++;
            escribir("calabozo-" + archivo + ".yaml", calabozo(Integer.parseInt(numero), BOSS));
        }

        assertThatThrownBy(this::cargar)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("consecutivos")
                .hasMessageContaining(archivoQueSobra);
    }

    @Test
    void falla_si_falta_el_numero_en_vez_de_tomarlo_como_cero() throws IOException {
        escribir("calabozo-1.yaml", calabozo(1, BOSS).replace("numero: 1\n", ""));

        assertThatThrownBy(this::cargar)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("calabozo-1.yaml")
                .hasMessageContaining("Falta el campo numero");
    }

    @Test
    void falla_si_un_calabozo_que_no_es_el_ultimo_tiene_boss_final() throws IOException {
        escribir("calabozo-1.yaml", calabozo(1, BOSS_FINAL));
        escribir("calabozo-2.yaml", calabozo(2, BOSS));

        assertThatThrownBy(this::cargar)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BOSS_FINAL")
                .hasMessageContaining("calabozo 1")
                .hasMessageContaining("calabozo-1.yaml");
    }

    @Test
    void acepta_el_boss_final_en_el_ultimo_calabozo() throws IOException {
        escribir("calabozo-1.yaml", calabozo(1, BOSS));
        escribir("calabozo-2.yaml", calabozo(2, BOSS_FINAL));

        assertThat(cargar().buscar(2).boss().tipo()).isEqualTo(BOSS_FINAL);
    }

    @Test
    void falla_ante_una_clave_desconocida_y_nombra_el_archivo() throws IOException {
        // "camnio" en vez de "camino": sin esta validación se ignoraría en silencio.
        escribir("calabozo-1.yaml",
                calabozo(1, BOSS).replace("contexto:", "camnio: ESTRANGULAR, contexto:"));

        assertThatThrownBy(this::cargar)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("calabozo-1.yaml")
                .hasMessageContaining("camnio");
    }

    @Test
    void falla_si_el_contenido_rompe_una_regla_del_dominio_y_nombra_el_archivo() throws IOException {
        escribir("calabozo-1.yaml",
                calabozo(1, BOSS).replace("efectividad: CRITICO", "efectividad: PARCIAL"));

        assertThatThrownBy(this::cargar)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("calabozo-1.yaml")
                .hasMessageContaining("CRITICO");
    }

    @Test
    void los_textos_no_arrastran_el_salto_de_linea_final_del_yaml() throws IOException {
        escribir("calabozo-1.yaml", calabozo(1, BOSS));

        assertThat(cargar().buscar(1).introduccion()).isEqualTo("Primera línea.\nSegunda línea.");
    }

    private CalabozoYamlRepository cargar() {
        return new CalabozoYamlRepository("file:" + carpeta.toAbsolutePath() + "/calabozo-*.yaml");
    }

    private void escribir(String archivo, String yaml) throws IOException {
        Files.writeString(carpeta.resolve(archivo), yaml);
    }

    /** Un calabozo mínimo válido: un único enemigo, el boss, con las situaciones justas para su tipo. */
    private static String calabozo(int numero, TipoEnemigo tipoDelBoss) {
        StringBuilder yaml = new StringBuilder("""
                numero: %d
                nombre: Calabozo de prueba %d
                introduccion: |
                  Primera línea.
                  Segunda línea.
                enemigos:
                  - id: c%d-boss
                    nombre: Boss de prueba
                    tipo: %s
                    concepto: Concepto de prueba
                    situaciones:
                """.formatted(numero, numero, numero, tipoDelBoss));
        List<String> caminos = caminosPara(tipoDelBoss);
        for (int i = 0; i < caminos.size(); i++) {
            yaml.append("      - {id: c%d-boss-%d, %scontexto: Contexto, codigo: viejo(), "
                    .formatted(numero, i + 1, caminos.get(i)))
                    .append("codigoArreglado: nuevo(), hechizos: [")
                    .append(HECHIZOS)
                    .append("]}\n");
        }
        return yaml.toString();
    }

    /** Una entrada por situación: vacía si es común, o el campo camino si es de la fase final. */
    private static List<String> caminosPara(TipoEnemigo tipo) {
        if (tipo != BOSS_FINAL) {
            return Collections.nCopies(6, "");
        }
        List<String> caminos = new ArrayList<>(Collections.nCopies(4, ""));
        caminos.addAll(Collections.nCopies(3, "camino: ESTRANGULAR, "));
        caminos.addAll(Collections.nCopies(3, "camino: REFACTOR_INTERNO, "));
        return caminos;
    }
}
