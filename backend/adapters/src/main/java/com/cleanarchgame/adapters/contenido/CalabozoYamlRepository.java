package com.cleanarchgame.adapters.contenido;

import com.cleanarchgame.application.NoEncontradoException;
import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.domain.Calabozo;
import com.cleanarchgame.domain.Camino;
import com.cleanarchgame.domain.Efectividad;
import com.cleanarchgame.domain.Enemigo;
import com.cleanarchgame.domain.Hechizo;
import com.cleanarchgame.domain.Situacion;
import com.cleanarchgame.domain.TipoEnemigo;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Adapter de contenido: lee los calabozos de archivos YAML y los traduce a los records del
 * dominio. El contenido es datos, no código: corregir una explicación no obliga a tocar Java.
 *
 * <p>Carga todo al construirse y después es inmutable. Si el contenido está roto falla en ese
 * momento, al arrancar la aplicación, y no en medio de la partida de alguien.
 */
public class CalabozoYamlRepository implements CalabozoRepository {

    private static final String CONTENIDO_DEL_JUEGO = "classpath*:contenido/calabozo-*.yaml";

    /** Una clave mal escrita (por ejemplo {@code camnio}) tiene que fallar, no ignorarse. */
    private static final YAMLMapper YAML = YAMLMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    /** Ordenados por número: el calabozo {@code n} está en la posición {@code n - 1}. */
    private final List<Calabozo> calabozos;

    public CalabozoYamlRepository() {
        this(CONTENIDO_DEL_JUEGO);
    }

    /** Carga los archivos que coinciden con {@code patron} (sintaxis de recursos de Spring). */
    CalabozoYamlRepository(String patron) {
        List<Archivo> archivos = leerTodos(patron).stream()
                .sorted(Comparator.comparingInt(archivo -> archivo.calabozo().numero()))
                .toList();
        validarNumeracion(archivos, patron);
        validarQueSoloElUltimoTieneBossFinal(archivos);
        this.calabozos = archivos.stream().map(Archivo::calabozo).toList();
    }

    @Override
    public Calabozo buscar(int numero) {
        if (numero < 1 || numero > calabozos.size()) {
            throw new NoEncontradoException("No existe el calabozo " + numero);
        }
        return calabozos.get(numero - 1);
    }

    @Override
    public int cantidad() {
        return calabozos.size();
    }

    private static List<Archivo> leerTodos(String patron) {
        Resource[] recursos;
        try {
            recursos = new PathMatchingResourcePatternResolver().getResources(patron);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo buscar el contenido en " + patron, e);
        }
        return Arrays.stream(recursos).map(CalabozoYamlRepository::leer).toList();
    }

    private static Archivo leer(Resource recurso) {
        try (InputStream yaml = recurso.getInputStream()) {
            return new Archivo(recurso.getFilename(), YAML.readValue(yaml, CalabozoYaml.class).aDominio());
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException(
                    "Contenido inválido en " + recurso.getFilename() + ": " + e.getMessage(), e);
        }
    }

    private static void validarNumeracion(List<Archivo> archivos, String patron) {
        if (archivos.isEmpty()) {
            throw new IllegalStateException("No se encontró ningún calabozo en " + patron);
        }
        for (int i = 0; i < archivos.size(); i++) {
            int esperado = i + 1;
            Archivo archivo = archivos.get(i);
            if (archivo.calabozo().numero() != esperado) {
                throw new IllegalStateException(
                        "Los calabozos tienen que ser consecutivos desde el 1, sin huecos ni repetidos: "
                                + "se esperaba el " + esperado + " y " + archivo.nombre()
                                + " trae el " + archivo.calabozo().numero());
            }
        }
    }

    /** Vencer a un BOSS_FINAL termina el juego, así que solo puede estar al final del último calabozo. */
    private static void validarQueSoloElUltimoTieneBossFinal(List<Archivo> archivos) {
        for (Archivo archivo : archivos.subList(0, archivos.size() - 1)) {
            if (archivo.calabozo().boss().tipo() == TipoEnemigo.BOSS_FINAL) {
                throw new IllegalStateException(
                        "El calabozo " + archivo.calabozo().numero() + " (" + archivo.nombre()
                                + ") tiene un BOSS_FINAL, pero vencerlo termina el juego: "
                                + "solo el último calabozo puede tenerlo");
            }
        }
    }

    /** Un calabozo junto con el archivo del que salió, para que los errores digan dónde mirar. */
    private record Archivo(String nombre, Calabozo calabozo) {}

    private static <A, B> List<B> traducir(List<A> lista, Function<A, B> traduccion) {
        return lista == null ? List.of() : lista.stream().map(traduccion).toList();
    }

    /** Los bloques {@code |} y {@code >} de YAML terminan en salto de línea; en pantalla sobra. */
    private static String texto(String valor) {
        return valor == null ? null : valor.stripTrailing();
    }

    // Forma de los archivos YAML. Son del adapter: el dominio no sabe que existe Jackson.

    /** {@code numero} es {@code Integer} para distinguir "falta" de 0: un {@code int} ausente valdría 0. */
    private record CalabozoYaml(Integer numero, String nombre, String introduccion, List<EnemigoYaml> enemigos) {
        Calabozo aDominio() {
            if (numero == null) {
                throw new IllegalArgumentException("Falta el campo numero");
            }
            return new Calabozo(numero, texto(nombre), texto(introduccion),
                    traducir(enemigos, EnemigoYaml::aDominio));
        }
    }

    private record EnemigoYaml(
            String id, String nombre, TipoEnemigo tipo, String concepto, List<SituacionYaml> situaciones) {
        Enemigo aDominio() {
            return new Enemigo(id, texto(nombre), tipo, texto(concepto),
                    traducir(situaciones, SituacionYaml::aDominio));
        }
    }

    private record SituacionYaml(
            String id,
            String contexto,
            String codigo,
            String codigoArreglado,
            Camino camino,
            List<HechizoYaml> hechizos) {
        Situacion aDominio() {
            return new Situacion(id, texto(contexto), texto(codigo), texto(codigoArreglado), camino,
                    traducir(hechizos, HechizoYaml::aDominio));
        }
    }

    private record HechizoYaml(String id, String nombre, Efectividad efectividad, String explicacion) {
        Hechizo aDominio() {
            return new Hechizo(id, texto(nombre), efectividad, texto(explicacion));
        }
    }
}
