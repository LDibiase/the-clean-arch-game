package com.cleanarchgame.application.vista;

import com.cleanarchgame.application.port.CalabozoRepository;
import com.cleanarchgame.domain.Calabozo;
import com.cleanarchgame.domain.Combate;
import com.cleanarchgame.domain.Enemigo;
import com.cleanarchgame.domain.EstadoCombate;
import com.cleanarchgame.domain.Hechizo;
import com.cleanarchgame.domain.Partida;
import com.cleanarchgame.domain.Situacion;
import com.cleanarchgame.domain.TipoEnemigo;
import java.util.List;
import java.util.Set;

/** Traduce una {@link Partida} a las vistas que consume el adaptador web. Solo lee, nunca modifica. */
public class VistaPartidaAssembler {

    private final CalabozoRepository calabozos;
    private final String repoUrl;

    public VistaPartidaAssembler(CalabozoRepository calabozos, String repoUrl) {
        this.calabozos = calabozos;
        this.repoUrl = repoUrl;
    }

    public VistaPartida ensamblar(Partida partida) {
        Calabozo calabozo = calabozos.buscar(partida.calabozoActual());
        int total = calabozos.cantidad();
        VistaCombate combate = partida.combate().map(c -> vistaCombate(c, calabozo)).orElse(null);
        return new VistaPartida(
                partida.apodo(),
                vistaCalabozo(partida, calabozo, total),
                combate,
                partida.puedeBajar(calabozo, total),
                partida.terminada(),
                partida.caminoElegido().map(Enum::name).orElse(null),
                partida.terminada() ? repoUrl : null);
    }

    private VistaCalabozo vistaCalabozo(Partida partida, Calabozo calabozo, int total) {
        Set<String> vencidos = partida.enemigosVencidos();
        List<VistaEnemigo> enemigos = calabozo.enemigos().stream()
                .map(e -> new VistaEnemigo(e.id(), e.nombre(), e.tipo().name(), e.concepto(),
                        vencidos.contains(e.id()), disponible(partida, calabozo, e)))
                .toList();
        return new VistaCalabozo(calabozo.numero(), total, calabozo.nombre(), calabozo.introduccion(), enemigos);
    }

    /**
     * Se puede enfrentar si no hay combate abierto y es el siguiente en orden, o es el boss final de una partida
     * terminada.
     */
    private boolean disponible(Partida partida, Calabozo calabozo, Enemigo enemigo) {
        if (hayCombateAbierto(partida)) {
            return false;
        }
        boolean esElSiguiente = calabozo.siguienteA(partida.enemigosVencidos()).filter(enemigo::equals).isPresent();
        boolean esElBossFinalDeUnaPartidaTerminada = partida.terminada()
                && enemigo.tipo() == TipoEnemigo.BOSS_FINAL
                && enemigo.equals(calabozo.boss());
        return esElSiguiente || esElBossFinalDeUnaPartidaTerminada;
    }

    private boolean hayCombateAbierto(Partida partida) {
        return partida.combate()
                .map(c -> c.estado() == EstadoCombate.EN_CURSO || c.estado() == EstadoCombate.ESPERANDO_CAMINO)
                .orElse(false);
    }

    private VistaCombate vistaCombate(Combate combate, Calabozo calabozo) {
        Enemigo enemigo = calabozo.enemigo(combate.enemigoId());
        VistaSituacion situacion = combate.estado() == EstadoCombate.EN_CURSO
                ? vistaSituacion(combate, enemigo)
                : null;
        return new VistaCombate(combate.enemigoId(), combate.vidaEnemigo(), enemigo.tipo().vida(),
                combate.corazones(), Combate.CORAZONES_INICIALES, combate.estado().name(), situacion);
    }

    private VistaSituacion vistaSituacion(Combate combate, Enemigo enemigo) {
        Situacion situacion = combate.situacionActual(enemigo);
        List<VistaHechizo> hechizos = combate.ordenHechizos().stream()
                .map(situacion::hechizo)
                .map(this::vistaHechizo)
                .toList();
        return new VistaSituacion(situacion.contexto(), situacion.codigo(), hechizos);
    }

    private VistaHechizo vistaHechizo(Hechizo hechizo) {
        return new VistaHechizo(hechizo.id(), hechizo.nombre());
    }
}
