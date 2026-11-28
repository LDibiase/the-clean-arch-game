import type { MouseEvent } from 'react'

/**
 * Ignora el segundo clic de un doble clic (`detail` 2 o más). Cuando un botón desaparece y otro se
 * monta en el mismo lugar, ese segundo clic cae sobre el nuevo y activaría algo que nadie eligió.
 * La activación por teclado trae `detail` 0 y pasa.
 */
export function sinDobleClic(accion: () => void) {
  return (evento: MouseEvent) => {
    if (evento.detail > 1) return
    accion()
  }
}
