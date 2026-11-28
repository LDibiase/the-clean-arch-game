import { useEffect, useRef } from 'react'

// Cuando aparece una pantalla o una situación nueva, se ve su principio. En un celular, enfocar el
// primer hechizo bajaba la página hasta él y el nombre del enemigo quedaba fuera de vista.

/** Lleva a la vista el principio de la pantalla (el `main`) que contiene a `elemento`. */
export function mostrarElPrincipio(elemento: Element | null): void {
  elemento?.closest('main')?.scrollIntoView({ block: 'start' })
}

/**
 * Mueve el foco a `destino` sin que el navegador desplace la página hasta él, y muestra el
 * principio de la pantalla. El orden del teclado no cambia: el siguiente Tab sigue desde `destino`.
 */
export function enfocarDesdeArriba(destino: HTMLElement | null): void {
  if (destino === null) return
  destino.focus({ preventScroll: true })
  mostrarElPrincipio(destino)
}

/**
 * Para el `main` de una pantalla que no mueve el foco: al aparecer, y cada vez que cambia `clave`
 * (por ejemplo, el calabozo), se muestra su principio.
 */
export function useMostrarElPrincipio<T extends HTMLElement>(clave?: unknown) {
  const ref = useRef<T>(null)
  useEffect(() => {
    mostrarElPrincipio(ref.current)
  }, [clave])
  return ref
}
