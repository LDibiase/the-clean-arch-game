package com.cleanarchgame.adapters.persistence;

import com.cleanarchgame.domain.Camino;
import com.cleanarchgame.domain.Combate;
import com.cleanarchgame.domain.EstadoCombate;
import com.cleanarchgame.domain.Partida;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/** Traduce entre la fila de la base de datos y el modelo de dominio, en ambos sentidos. */
final class PartidaMapper {

    private static final String SEPARADOR = ",";

    private PartidaMapper() {
    }

    static Partida aDominio(PartidaEntity entity) {
        Combate combate = entity.combateEnemigoId == null ? null : Combate.rehidratar(
                entity.combateEnemigoId,
                entity.combateVidaEnemigo,
                entity.combateCorazones,
                entity.combateCursor,
                entity.combateRonda,
                aLista(entity.combateOrdenHechizos),
                entity.combateCamino == null ? null : Camino.valueOf(entity.combateCamino),
                EstadoCombate.valueOf(entity.combateEstado));
        return Partida.rehidratar(
                entity.jugadorId,
                entity.apodo,
                entity.calabozoActual,
                new HashSet<>(aLista(entity.enemigosVencidos)),
                entity.rondasJugadas,
                combate,
                entity.caminoElegido == null ? null : Camino.valueOf(entity.caminoElegido),
                entity.terminada);
    }

    /** Copia los campos de la partida sobre la entity indicada (nueva o ya gestionada), sin tocar su versión. */
    static void copiarA(Partida partida, PartidaEntity entity) {
        entity.apodo = partida.apodo();
        entity.calabozoActual = partida.calabozoActual();
        entity.enemigosVencidos = String.join(SEPARADOR, partida.enemigosVencidos());
        entity.caminoElegido = partida.caminoElegido().map(Enum::name).orElse(null);
        entity.terminada = partida.terminada();
        entity.rondasJugadas = partida.rondasJugadas();
        Combate combate = partida.combate().orElse(null);
        if (combate == null) {
            entity.combateEnemigoId = null;
            entity.combateVidaEnemigo = null;
            entity.combateCorazones = null;
            entity.combateCursor = null;
            entity.combateRonda = null;
            entity.combateOrdenHechizos = null;
            entity.combateCamino = null;
            entity.combateEstado = null;
            return;
        }
        entity.combateEnemigoId = combate.enemigoId();
        entity.combateVidaEnemigo = combate.vidaEnemigo();
        entity.combateCorazones = combate.corazones();
        entity.combateCursor = combate.cursor();
        entity.combateRonda = combate.ronda();
        entity.combateOrdenHechizos = String.join(SEPARADOR, combate.ordenHechizos());
        entity.combateCamino = combate.camino() == null ? null : combate.camino().name();
        entity.combateEstado = combate.estado().name();
    }

    private static List<String> aLista(String texto) {
        return texto.isEmpty() ? List.of() : Arrays.asList(texto.split(SEPARADOR));
    }
}
