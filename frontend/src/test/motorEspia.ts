import { vi } from 'vitest'
import type { Motor } from '../sonido/motor'
import type { Efecto, Tema } from '../sonido/tipos'

/** Un motor que no suena: anota los temas y los efectos que se le piden, en orden. */
export function motorEspia(disponible = true) {
  const temas: Tema[] = []
  const efectos: Efecto[] = []
  const motor = {
    get disponible() {
      return disponible
    },
    iniciar: vi.fn<Motor['iniciar']>(),
    silenciar: vi.fn<Motor['silenciar']>(),
    pausar: vi.fn<Motor['pausar']>(),
    tocarTema: vi.fn<Motor['tocarTema']>((tema) => {
      temas.push(tema)
    }),
    tocarEfecto: vi.fn<Motor['tocarEfecto']>((efecto) => {
      efectos.push(efecto)
    }),
    detener: vi.fn<Motor['detener']>(),
    suscribir: vi.fn<Motor['suscribir']>(() => () => {}),
    temas,
    efectos,
  }
  return motor satisfies Motor
}
