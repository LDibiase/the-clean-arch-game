import { createContext, useContext } from 'react'
import type { Efecto, Tema } from './tipos'

export interface Sonido {
  /** false sin Web Audio (o si el navegador no dejó usarlo): no hay sonido ni botón. */
  disponible: boolean
  silenciado: boolean
  alternar: () => void
  /** El tema de la pantalla que se ve. Pedir el que ya suena no lo reinicia. */
  tema: (tema: Tema) => void
  efecto: (efecto: Efecto) => void
}

/** Sin proveedor no hay sonido: todo es una operación vacía y el botón no se dibuja. */
const SIN_SONIDO: Sonido = {
  disponible: false,
  silenciado: false,
  alternar: () => {},
  tema: () => {},
  efecto: () => {},
}

export const ContextoDeSonido = createContext<Sonido>(SIN_SONIDO)

/** Marca del botón de sonido: tocarlo no cuenta como el gesto que arranca la música (puede ser para silenciarla). */
export const ATRIBUTO_DEL_BOTON = 'data-boton-sonido'

export function useSonido(): Sonido {
  return useContext(ContextoDeSonido)
}
