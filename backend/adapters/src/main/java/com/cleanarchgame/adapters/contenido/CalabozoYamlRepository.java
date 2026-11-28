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
        List<Calabozo> cargados = leerTodos(patron).stream()
                .sorted(Comparator.comparingInt(Calabozo::numero))
                .toList();
        validarNumeracion(cargados, patron);
        validarQueSoloElUltimoTieneBossFinal(cargados);
        this.calabozos = cargados;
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

    private static List<Calabozo> leerTodos(String patron) {
        Resource[] archivos;
        try {
            archivos = new PathMatchingResourcePatternResolver().getResources(patron);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo buscar el contenido en " + patron, e);
        }
        return Arrays.stream(archivos).map(CalabozoYamlRepository::leer).toList();
    }

    private static Calabozo leer(Resource archivo) {
        try (InputStream yaml = archivo.getInputStream()) {
            return YAML.readValue(yaml, CalabozoYaml.class).aDominio();
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException(
                    "Contenido inválido en " + archivo.getFilename() + ": " + e.getMessage(), e);
        }
    }

    private static void validarNumeracion(List<Calabozo> calabozos, String patron) {
        if (calabozos.isEmpty()) {
            throw new IllegalStateException("No se encontró ningún calabozo en " + patron);
        }
        for (int i = 0; i < calabozos.size(); i++) {
            int esperado = i + 1;
            int encontrado = calabozos.get(i).numero();
            if (encontrado != esperado) {
                throw new IllegalStateException(
                        "Los calabozos tienen que ser consecutivos desde el 1, sin huecos ni repetidos: "
                                + "se esperaba el " + esperado + " y apareció el " + encontrado);
            }
        }
    }

    /** Vencer a un BOSS_FINAL termina el juego, así que solo puede estar al final del último calabozo. */
    private static void validarQueSoloElUltimoTieneBossFinal(List<Calabozo> calabozos) {
        for (Calabozo calabozo : calabozos.subList(0, calabozos.size() - 1)) {
            if (calabozo.boss().tipo() == TipoEnemigo.BOSS_FINAL) {
                throw new IllegalStateException(
                        "El calabozo " + calabozo.numero() + " tiene un BOSS_FINAL, pero vencerlo termina "
                                + "el juego: solo el último calabozo puede tenerlo");
            }
        }
    }

    private static <A, B> List<B> traducir(List<A> lista, Function<A, B> traduccion) {
        return lista == null ? List.of() : lista.stream().map(traduccion).toList();
    }

    /** Los bloques {@code |} y {@code >} de YAML terminan en salto de línea; en pantalla sobra. */
    private static String texto(String valor) {
        return valor == null ? null : valor.stripTrailing();
    }

    // Forma de los archivos YAML. Son del adapter: el dominio no sabe que existe Jackson.

    private record CalabozoYaml(int numero, String nombre, String introduccion, List<EnemigoYaml> enemigos) {
        Calabozo aDominio() {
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
