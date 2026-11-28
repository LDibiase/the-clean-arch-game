package com.cleanarchgame.ejemplo.contrato;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * El README cita código de antes/ y despues/. Este test comprueba que cada fragmento citado siga estando, tal cual,
 * en el archivo que nombra, y que cada link a un archivo del repositorio apunte a algo que existe. Así el README no
 * se queda viejo sin que nadie se entere.
 *
 * <p>Cada bloque {@code ```java} del README va precedido de {@code <!-- fragmento: ruta/al/Archivo.java -->}. Se
 * compara línea por línea sin la indentación y sin las líneas en blanco; una línea {@code // ...} en el fragmento
 * saltea lo que haya en el medio.
 */
class ReadmeAlDiaTest {

    private static final Path EJEMPLO = Path.of(System.getProperty("basedir", "")).toAbsolutePath().getParent();
    private static final Pattern FRAGMENTO =
            Pattern.compile("<!-- fragmento: (\\S+) -->\\s*```java\\n(.*?)```", Pattern.DOTALL);
    private static final Pattern LINK = Pattern.compile("]\\(([^)#\\s]+)(#[^)]*)?\\)");
    private static final String SALTO = "// ...";

    private final String readme = leer(EJEMPLO.resolve("README.md"));

    @Test
    void cada_fragmento_de_codigo_sigue_en_su_archivo() {
        Matcher fragmento = FRAGMENTO.matcher(readme);
        int verificados = 0;
        while (fragmento.find()) {
            Path archivo = EJEMPLO.resolve(fragmento.group(1));
            assertThat(archivo).as("el archivo que cita el README").exists();
            assertThat(estaEnOrden(fragmento.group(2), leer(archivo)))
                    .as("este fragmento ya no está en %s:%n%s", fragmento.group(1), fragmento.group(2))
                    .isTrue();
            verificados++;
        }
        assertThat(verificados)
                .as("cada bloque java del README dice de qué archivo sale")
                .isPositive()
                .isEqualTo(readme.split("```java", -1).length - 1);
    }

    @Test
    void cada_link_a_un_archivo_del_repositorio_existe() {
        Matcher link = LINK.matcher(readme);
        while (link.find()) {
            String destino = link.group(1);
            if (!destino.startsWith("http")) {
                assertThat(EJEMPLO.resolve(destino)).as("link del README").exists();
            }
        }
    }

    /** Cada tramo del fragmento (separados por "// ...") aparece entero y seguido en el código, en orden. */
    private static boolean estaEnOrden(String fragmento, String codigo) {
        List<String> lineas = sinIndentacion(codigo);
        int desde = 0;
        for (List<String> tramo : tramos(fragmento)) {
            int encontrado = buscar(lineas, tramo, desde);
            if (encontrado < 0) {
                return false;
            }
            desde = encontrado + tramo.size();
        }
        return true;
    }

    private static List<List<String>> tramos(String fragmento) {
        List<List<String>> tramos = new ArrayList<>();
        List<String> actual = new ArrayList<>();
        for (String linea : sinIndentacion(fragmento)) {
            if (linea.startsWith(SALTO)) {
                tramos.add(actual);
                actual = new ArrayList<>();
            } else {
                actual.add(linea);
            }
        }
        tramos.add(actual);
        tramos.removeIf(List::isEmpty);
        return tramos;
    }

    private static int buscar(List<String> lineas, List<String> tramo, int desde) {
        for (int i = desde; i + tramo.size() <= lineas.size(); i++) {
            if (lineas.subList(i, i + tramo.size()).equals(tramo)) {
                return i;
            }
        }
        return -1;
    }

    private static List<String> sinIndentacion(String texto) {
        return texto.lines().map(String::strip).filter(linea -> !linea.isEmpty()).toList();
    }

    private static String leer(Path archivo) {
        try {
            return Files.readString(archivo);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer " + archivo, e);
        }
    }
}
