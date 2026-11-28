import { useEffect, useRef } from 'react'
import type { Efectividad, VistaPartida, VistaRonda } from '../api/tipos'
import type { Pantalla } from '../estado/pantallaDe'
import type { Efecto, Tema } from './tipos'
import { useSonido } from './useSonido'

const EFECTO_DE_LA_RONDA: Record<Efectividad, Efecto> = { CRITICO: 'critico', PARCIAL: 'parcial', ERROR: 'error' }

function esJefe(partida: VistaPartida, enemigoId: string): boolean {
  const tipo = partida.calabozo.enemigos.find((enemigo) => enemigo.id === enemigoId)?.tipo
  return tipo === 'BOSS' || tipo === 'BOSS_FINAL'
}

/** El tema de una pantalla de la partida: la música sigue a lo que se ve. */
export function temaDePantalla(partida: VistaPartida, pantalla: Pantalla): Tema {
  const calabozo = partida.calabozo.numero
  switch (pantalla.pantalla) {
    case 'sala':
      return { clave: 'sala', calabozo }
    case 'final':
      return { clave: 'final' }
    // Solo se elige camino contra el jefe final: sigue su tema.
    case 'camino':
      return { clave: 'boss', calabozo }
    case 'combate':
      return { clave: esJefe(partida, pantalla.combate.enemigoId) ? 'boss' : 'combate', calabozo }
  }
}

/** Lo que suena cuando se ve el fin de un combate, o null si el combate sigue (o no hay). */
function efectoDelFin(partida: VistaPartida | null): Efecto | null {
  const combate = partida?.combate
  if (partida == null || combate == null) return null
  if (combate.estado === 'GANADO') return esJefe(partida, combate.enemigoId) ? 'calabozoSuperado' : 'vencido'
  if (combate.estado === 'PERDIDO') return 'derrota'
  return null
}

/**
 * Conecta la partida con el sonido. El tema sigue a la pantalla (`tema`; undefined deja sonar el que estaba,
 * por ejemplo mientras carga). Los efectos siguen a los hechos del juego, una vez cada uno:
 * - llega el resultado de una ronda: crítico, parcial o error;
 * - el jugador cierra la ronda que terminó el combate y ve su fin: vencido (o calabozo superado si era un
 *   jefe), o derrota.
 * Volver a dibujar el mismo resultado no lo repite, y recargar la página en un resultado o en un fin no suena:
 * no hubo ningún hecho, solo se muestra cómo quedó.
 */
export function useSonidoDeLaPartida(tema: Tema | undefined, ultimaRonda: VistaRonda | null, partida: VistaPartida | null): void {
  const { tema: pedirTema, efecto: pedirEfecto } = useSonido()

  // Se pide cuando cambia el tema, no en cada dibujo (pedir el mismo tampoco lo reiniciaría).
  const clave = tema?.clave
  const calabozo = tema?.calabozo
  useEffect(() => {
    if (clave !== undefined) pedirTema({ clave, calabozo })
  }, [clave, calabozo, pedirTema])

  // La última ronda que sonó (cada resultado es un objeto nuevo) y el fin que espera a que se cierre.
  const rondaQueSono = useRef<VistaRonda | null>(null)
  const finPendiente = useRef<Efecto | null>(null)
  useEffect(() => {
    if (ultimaRonda === rondaQueSono.current) return
    rondaQueSono.current = ultimaRonda
    if (ultimaRonda !== null) {
      pedirEfecto(EFECTO_DE_LA_RONDA[ultimaRonda.efectividad])
      finPendiente.current = efectoDelFin(ultimaRonda.partida)
      return
    }
    // El jugador cerró la ronda: si había terminado el combate, ahora se ve su fin.
    const fin = finPendiente.current
    finPendiente.current = null
    if (fin !== null && efectoDelFin(partida) === fin) pedirEfecto(fin)
  }, [ultimaRonda, partida, pedirEfecto])
}
