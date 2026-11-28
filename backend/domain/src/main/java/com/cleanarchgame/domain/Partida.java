package com.cleanarchgame.domain;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Progreso de un jugador por los calabozos. Decide qué enemigo toca, en qué ronda empieza cada combate, cuándo se
 * puede bajar y cuándo termina el juego; las reglas de cada pelea las resuelve {@link Combate}.
 */
public class Partida {

    private static final int MAX_APODO = 20;

    private final UUID jugadorId;
    private final String apodo;
    private int calabozoActual;
    /** Ids de los enemigos vencidos en el calabozo actual. */
    private final Set<String> enemigosVencidos;
    /**
     * Hechizos lanzados en toda la partida, en todos sus combates: es la ronda con la que empieza el próximo combate.
     * Solo crece, y sobrevive a los combates (también cuando bajar los descarta), así que un número de ronda nunca
     * vale en dos combates distintos.
     */
    private int rondasJugadas;
    private Combate combate;
    private Camino caminoElegido;
    private boolean terminada;

    private Partida(UUID jugadorId, String apodo, int calabozoActual, Set<String> enemigosVencidos,
            int rondasJugadas, Combate combate, Camino caminoElegido, boolean terminada) {
        this.jugadorId = jugadorId;
        this.apodo = apodo;
        this.calabozoActual = calabozoActual;
        this.enemigosVencidos = new HashSet<>(enemigosVencidos);
        this.rondasJugadas = rondasJugadas;
        this.combate = combate;
        this.caminoElegido = caminoElegido;
        this.terminada = terminada;
    }

    public static Partida nueva(UUID jugadorId, String apodo) {
        Validacion.requerido(jugadorId, "El id del jugador");
        Validacion.requerido(apodo, "El apodo");
        String recortado = apodo.trim();
        if (recortado.isEmpty() || recortado.length() > MAX_APODO) {
            throw new DatoInvalidoException("El apodo debe tener entre 1 y " + MAX_APODO + " caracteres");
        }
        return new Partida(jugadorId, recortado, 1, Set.of(), 0, null, null, false);
    }

    /**
     * Reconstruye una partida guardada, sin revalidar su historia (para el adapter de persistencia). Lo único que
     * ajusta es la cuenta de rondas: si quedó por detrás de la ronda del combate guardado, aunque sea uno huérfano, se
     * pone a la par. Puede pasar con una fila que una versión anterior siguió jugando sin conocer la cuenta; así, el
     * próximo combate no repite rondas que ese ya mostró.
     */
    public static Partida rehidratar(UUID jugadorId, String apodo, int calabozoActual,
            Set<String> enemigosVencidos, int rondasJugadas, Combate combate, Camino caminoElegido,
            boolean terminada) {
        int cuenta = combate == null ? rondasJugadas : Math.max(rondasJugadas, combate.ronda());
        return new Partida(jugadorId, apodo, calabozoActual, enemigosVencidos, cuenta, combate, caminoElegido,
                terminada);
    }

    public void iniciarCombate(Calabozo calabozo, String enemigoId, Barajador barajador) {
        verificarCalabozo(calabozo);
        if (hayCombateAbierto(calabozo)) {
            throw new ReglaVioladaException("Ya hay un combate sin terminar");
        }
        Enemigo enemigo = calabozo.enemigo(enemigoId);
        if (!puedeEnfrentar(calabozo, enemigo)) {
            throw new ReglaVioladaException("El enemigo " + enemigo.id() + " no es el que toca enfrentar");
        }
        combate = Combate.iniciar(enemigo, rondasJugadas, barajador);
    }

    /**
     * Se puede enfrentar con ningún combate abierto y siendo el siguiente en orden, o el boss final de una partida
     * terminada. Es exactamente la condición con la que {@link #iniciarCombate} acepta al enemigo.
     */
    public boolean puedeEnfrentar(Calabozo calabozo, Enemigo enemigo) {
        verificarCalabozo(calabozo);
        Validacion.requerido(enemigo, "El enemigo");
        return !hayCombateAbierto(calabozo)
                && (esElSiguiente(calabozo, enemigo) || esRepeticionDelBossFinal(calabozo, enemigo));
    }

    public ResultadoRonda lanzarHechizo(int ronda, String hechizoId, Calabozo calabozo, Barajador barajador) {
        verificarCalabozo(calabozo);
        Combate actual = combateObligatorio(calabozo);
        Enemigo enemigo = calabozo.enemigo(actual.enemigoId());
        ResultadoRonda resultado = actual.lanzar(ronda, hechizoId, enemigo, barajador);
        rondasJugadas++;
        if (actual.estado() == EstadoCombate.GANADO) {
            enemigosVencidos.add(enemigo.id());
            if (enemigo.tipo() == TipoEnemigo.BOSS_FINAL) {
                terminada = true;
                caminoElegido = actual.camino();
            }
        }
        return resultado;
    }

    public void elegirCamino(Camino camino, Calabozo calabozo, Barajador barajador) {
        verificarCalabozo(calabozo);
        Combate actual = combateObligatorio(calabozo);
        actual.elegirCamino(camino, calabozo.enemigo(actual.enemigoId()), barajador);
    }

    /** Se puede bajar con el boss vencido, un calabozo más abajo y ningún combate abierto. */
    public boolean puedeBajar(Calabozo calabozo, int totalCalabozos) {
        verificarCalabozo(calabozo);
        return enemigosVencidos.contains(calabozo.boss().id())
                && calabozoActual < totalCalabozos
                && !hayCombateAbierto(calabozo);
    }

    public void bajar(Calabozo calabozo, int totalCalabozos) {
        if (!puedeBajar(calabozo, totalCalabozos)) {
            throw new ReglaVioladaException("No se puede bajar desde el calabozo " + calabozoActual);
        }
        calabozoActual++;
        enemigosVencidos.clear();
        combate = null;
    }

    private void verificarCalabozo(Calabozo calabozo) {
        Validacion.requerido(calabozo, "El calabozo");
        if (calabozo.numero() != calabozoActual) {
            throw new IllegalArgumentException(
                    "El calabozo " + calabozo.numero() + " no es el actual (" + calabozoActual + ")");
        }
    }

    /** El de {@link #combateEn}, sin volver a verificar el calabozo (quien llama ya lo hizo). */
    private Optional<Combate> combateVigente(Calabozo calabozo) {
        return Optional.ofNullable(combate).filter(c -> calabozo.tieneEnemigo(c.enemigoId()));
    }

    private Combate combateObligatorio(Calabozo calabozo) {
        return combateVigente(calabozo).orElseThrow(() -> new ReglaVioladaException("No hay un combate iniciado"));
    }

    private boolean hayCombateAbierto(Calabozo calabozo) {
        return combateVigente(calabozo)
                .filter(c -> c.estado() == EstadoCombate.EN_CURSO || c.estado() == EstadoCombate.ESPERANDO_CAMINO)
                .isPresent();
    }

    private boolean esElSiguiente(Calabozo calabozo, Enemigo enemigo) {
        return calabozo.siguienteA(enemigosVencidos).filter(enemigo::equals).isPresent();
    }

    /** Terminada la partida, el boss final se puede volver a enfrentar para probar el otro camino. */
    private boolean esRepeticionDelBossFinal(Calabozo calabozo, Enemigo enemigo) {
        return terminada && enemigo.tipo() == TipoEnemigo.BOSS_FINAL && enemigo.equals(calabozo.boss());
    }

    public UUID jugadorId() {
        return jugadorId;
    }

    public String apodo() {
        return apodo;
    }

    public int calabozoActual() {
        return calabozoActual;
    }

    public Set<String> enemigosVencidos() {
        return Set.copyOf(enemigosVencidos);
    }

    /** Hechizos lanzados en toda la partida: la ronda con la que empieza el próximo combate. */
    public int rondasJugadas() {
        return rondasJugadas;
    }

    /**
     * El combate guardado, si su enemigo sigue en el calabozo: el que se puede jugar y mostrar. Una edición del
     * contenido que renombra o saca a ese enemigo lo deja sin contra quién pelear: cuenta como si no hubiera combate, y
     * el próximo {@link #iniciarCombate} lo reemplaza.
     */
    public Optional<Combate> combateEn(Calabozo calabozo) {
        verificarCalabozo(calabozo);
        return combateVigente(calabozo);
    }

    /** El combate tal como se guardó, para persistirlo. Para jugarlo o mostrarlo, {@link #combateEn}. */
    public Optional<Combate> combate() {
        return Optional.ofNullable(combate);
    }

    public Optional<Camino> caminoElegido() {
        return Optional.ofNullable(caminoElegido);
    }

    public boolean terminada() {
        return terminada;
    }
}
