package com.cleanarchgame.domain;

import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;

/**
 * Combate por turnos contra un enemigo. Solo guarda el id del enemigo para poder persistirse.
 *
 * <p>Lo que lo cambia ({@code iniciar}, {@code lanzar}, {@code elegirCamino}) es visible solo dentro del paquete: se
 * juega a través de {@link Partida}, la raíz del agregado, y el compilador no deja que un caso de uso lo esquive.
 */
public class Combate {

    public static final int CORAZONES_INICIALES = 5;

    private final String enemigoId;
    private int vidaEnemigo;
    private int corazones;
    private int cursor;
    /**
     * La ronda de la partida por la que va el combate: empieza donde iba la cuenta de la partida y avanza con cada
     * hechizo lanzado, acierto o error; {@code cursor} cuenta situaciones.
     */
    private int ronda;
    private List<String> ordenHechizos;
    private Camino camino;
    private EstadoCombate estado;

    private Combate(String enemigoId, int vidaEnemigo, int corazones, int cursor, int ronda,
            List<String> ordenHechizos, Camino camino, EstadoCombate estado) {
        this.enemigoId = enemigoId;
        this.vidaEnemigo = vidaEnemigo;
        this.corazones = corazones;
        this.cursor = cursor;
        this.ronda = ronda;
        this.ordenHechizos = List.copyOf(ordenHechizos);
        this.camino = camino;
        this.estado = estado;
    }

    /**
     * Empieza el combate en la ronda {@code ronda}, la que sigue en la partida: un combate nuevo no vuelve a 0, así que
     * una ronda que se mostró en otro combate nunca vale en este.
     */
    static Combate iniciar(Enemigo enemigo, int ronda, Barajador barajador) {
        Validacion.requerido(enemigo, "El enemigo");
        Validacion.requerido(barajador, "El barajador");
        List<String> orden = barajador.barajar(idsDe(enemigo.situacionesDe(null).get(0).hechizos()));
        return new Combate(enemigo.id(), enemigo.tipo().vida(), CORAZONES_INICIALES, 0, ronda, orden, null,
                EstadoCombate.EN_CURSO);
    }

    /** Reconstruye un combate guardado, sin revalidar su historia (para el adapter de persistencia). */
    public static Combate rehidratar(String enemigoId, int vidaEnemigo, int corazones, int cursor, int ronda,
            List<String> ordenHechizos, Camino camino, EstadoCombate estado) {
        return new Combate(enemigoId, vidaEnemigo, corazones, cursor, ronda, ordenHechizos, camino, estado);
    }

    /**
     * Lanza un hechizo contra la situación actual. {@code ronda} es la ronda que el jugador tenía a la vista al
     * elegirlo: todas las situaciones usan las mismas letras, así que un pedido repetido (un reintento, otra pestaña)
     * sería un lanzamiento válido contra la situación siguiente, y el de una pestaña que se quedó en un combate
     * anterior, uno contra este. Solo vale el de la ronda actual.
     */
    ResultadoRonda lanzar(int ronda, String hechizoId, Enemigo enemigo, Barajador barajador) {
        if (estado != EstadoCombate.EN_CURSO) {
            throw new ReglaVioladaException("El combate no está en curso: " + estado);
        }
        if (ronda != this.ronda) {
            throw new ReglaVioladaException("Ese hechizo es de otra ronda: el combate va por la ronda " + this.ronda);
        }
        Situacion situacion = situacionActual(enemigo);
        Hechizo hechizo = situacion.hechizo(hechizoId);
        Efectividad efectividad = hechizo.efectividad();
        this.ronda++;

        if (efectividad == Efectividad.ERROR) {
            corazones--;
            if (corazones <= 0) {
                estado = EstadoCombate.PERDIDO;
            } else {
                // Se baraja el orden que ve el jugador: la misma situación, con los hechizos en otro orden.
                ordenHechizos = List.copyOf(barajador.barajar(idsDe(hechizosEnOrden(enemigo))));
            }
            return new ResultadoRonda(efectividad, hechizo.explicacion(), null, 0, List.of(),
                    situacion.id(), hechizo.id());
        }

        int vidaAntes = vidaEnemigo;
        vidaEnemigo = Math.max(vidaMinimaDeLaFase(enemigo), vidaEnemigo - efectividad.danio());
        int danioAplicado = vidaAntes - vidaEnemigo;
        if (vidaEnemigo == 0) {
            estado = EstadoCombate.GANADO;
        } else if (terminoLaFaseComun(enemigo)) {
            esperarCamino();
        } else {
            cursor++;
            ordenHechizos = List.copyOf(barajador.barajar(idsDe(situacionActual(enemigo).hechizos())));
        }
        return new ResultadoRonda(efectividad, hechizo.explicacion(), situacion.codigoArreglado(),
                danioAplicado, otrasOpciones(situacion, hechizo), situacion.id(), hechizo.id());
    }

    /** Los hechizos que no se eligieron, CRITICO primero, luego PARCIAL y luego ERROR; en cada grupo, como en el contenido. */
    private static List<OpcionNoElegida> otrasOpciones(Situacion situacion, Hechizo elegido) {
        return Stream.of(Efectividad.CRITICO, Efectividad.PARCIAL, Efectividad.ERROR)
                .flatMap(efectividad -> situacion.hechizos().stream()
                        .filter(h -> h.efectividad() == efectividad && !h.id().equals(elegido.id())))
                .map(h -> new OpcionNoElegida(h.nombre(), h.efectividad(), h.explicacion()))
                .toList();
    }

    /** Elige el camino del boss final: empieza la fase de camino con su primera situación. */
    void elegirCamino(Camino camino, Enemigo enemigo, Barajador barajador) {
        verificarEnemigo(enemigo);
        if (estado != EstadoCombate.ESPERANDO_CAMINO) {
            throw new ReglaVioladaException("No se puede elegir camino: el combate está " + estado);
        }
        Validacion.requerido(camino, "El camino");
        Validacion.requerido(barajador, "El barajador");
        this.camino = camino;
        this.cursor = 0;
        this.ordenHechizos = List.copyOf(barajador.barajar(idsDe(enemigo.situacionesDe(camino).get(0).hechizos())));
        this.estado = EstadoCombate.EN_CURSO;
    }

    /**
     * Los hechizos de la situación actual, en el orden en que se le muestran al jugador: el guardado, mientras sea un
     * orden de los hechizos de esa situación. Si el contenido cambió después de guardarlo (una letra renombrada, un
     * hechizo de más o de menos, una situación agregada, sacada o movida), deja de serlo y se usa el orden de la
     * propia situación: el combate sigue en lugar de quedar trabado.
     */
    public List<Hechizo> hechizosEnOrden(Enemigo enemigo) {
        Situacion situacion = situacionActual(enemigo);
        List<String> ids = idsDe(situacion.hechizos());
        boolean vigente = ordenHechizos.size() == ids.size() && new HashSet<>(ordenHechizos).equals(new HashSet<>(ids));
        return vigente ? ordenHechizos.stream().map(situacion::hechizo).toList() : situacion.hechizos();
    }

    public Situacion situacionActual(Enemigo enemigo) {
        verificarEnemigo(enemigo);
        if (estado == EstadoCombate.ESPERANDO_CAMINO) {
            throw new ReglaVioladaException("No hay situación actual: el combate espera la elección de camino");
        }
        List<Situacion> situaciones = enemigo.situacionesDe(camino);
        return situaciones.get(cursor % situaciones.size());
    }

    private void verificarEnemigo(Enemigo enemigo) {
        if (!enemigo.id().equals(enemigoId)) {
            throw new IllegalArgumentException(
                    "El enemigo " + enemigo.id() + " no es el del combate (" + enemigoId + ")");
        }
    }

    /** Vida por debajo de la cual no se puede bajar en la fase actual: 0, o el tramo común del boss final. */
    private int vidaMinimaDeLaFase(Enemigo enemigo) {
        if (camino != null) {
            return 0;
        }
        return enemigo.tipo().vida() - enemigo.tipo().vidaFaseComun();
    }

    private boolean terminoLaFaseComun(Enemigo enemigo) {
        return camino == null && vidaEnemigo == vidaMinimaDeLaFase(enemigo);
    }

    private void esperarCamino() {
        estado = EstadoCombate.ESPERANDO_CAMINO;
        ordenHechizos = List.of();
    }

    private static List<String> idsDe(List<Hechizo> hechizos) {
        return hechizos.stream().map(Hechizo::id).toList();
    }

    public String enemigoId() {
        return enemigoId;
    }

    public int vidaEnemigo() {
        return vidaEnemigo;
    }

    public int corazones() {
        return corazones;
    }

    public int cursor() {
        return cursor;
    }

    public int ronda() {
        return ronda;
    }

    public List<String> ordenHechizos() {
        return ordenHechizos;
    }

    public Camino camino() {
        return camino;
    }

    public EstadoCombate estado() {
        return estado;
    }
}
