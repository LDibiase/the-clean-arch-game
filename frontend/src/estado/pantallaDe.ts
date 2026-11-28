import type { VistaPartida, VistaRonda } from '../api/tipos'

export type Pantalla = 'combate' | 'camino' | 'final' | 'sala'

/**
 * Qué pantalla corresponde a una partida ya registrada. Una rama por estado, en este orden:
 * - ronda pendiente de cerrar: el combate (muestra el resultado, aunque el combate ya haya terminado)
 * - combate ESPERANDO_CAMINO: la elección de camino
 * - combate EN_CURSO, PERDIDO o GANADO sin descartar: el combate
 * - partida terminada (y el jugador no pidió mirar la sala): el final
 * - cualquier otro caso: la sala del calabozo
 */
export function pantallaDe(
  partida: VistaPartida,
  ultimaRonda: VistaRonda | null,
  victoriaDescartada: boolean,
  viendoSala: boolean,
): Pantalla {
  const combate = partida.combate
  if (combate !== null && ultimaRonda !== null) return 'combate'
  if (combate?.estado === 'ESPERANDO_CAMINO') return 'camino'
  if (combate !== null && !(combate.estado === 'GANADO' && victoriaDescartada)) return 'combate'
  if (partida.terminada && !viendoSala) return 'final'
  return 'sala'
}
