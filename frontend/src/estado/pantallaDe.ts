import type { VistaCombate, VistaPartida, VistaRonda } from '../api/tipos'

/** La pantalla elegida, con el combate ya comprobado en las que lo necesitan. */
export type Pantalla =
  | { pantalla: 'combate'; combate: VistaCombate }
  | { pantalla: 'camino'; combate: VistaCombate }
  | { pantalla: 'final' }
  | { pantalla: 'sala' }

/**
 * Qué pantalla corresponde a una partida ya registrada. Una rama por estado, en este orden:
 * - ronda pendiente de cerrar: el combate (muestra el resultado, aunque el combate ya haya terminado)
 * - combate ESPERANDO_CAMINO: la elección de camino
 * - combate EN_CURSO, PERDIDO o GANADO sin cerrar: el combate
 * - partida terminada (y el jugador no pidió mirar la sala): el final
 * - cualquier otro caso: la sala del calabozo
 *
 * `finCerrado`: el jugador ya cerró la pantalla de fin del combate (la victoria, o la derrota de una
 * revancha en una partida terminada, que se puede dejar para ver el final).
 */
export function pantallaDe(
  partida: VistaPartida,
  ultimaRonda: VistaRonda | null,
  finCerrado: boolean,
  viendoSala: boolean,
): Pantalla {
  const combate = partida.combate
  if (combate !== null && ultimaRonda !== null) return { pantalla: 'combate', combate }
  if (combate?.estado === 'ESPERANDO_CAMINO') return { pantalla: 'camino', combate }
  if (combate !== null) {
    const sePuedeCerrar = combate.estado === 'GANADO' || (combate.estado === 'PERDIDO' && partida.terminada)
    if (!(sePuedeCerrar && finCerrado)) return { pantalla: 'combate', combate }
  }
  if (partida.terminada && !viendoSala) return { pantalla: 'final' }
  return { pantalla: 'sala' }
}
