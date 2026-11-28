const CLAVE = 'cag.sonido'

// Si localStorage no se puede usar (modo privado, almacenamiento bloqueado), la preferencia vive en memoria
// mientras dure la visita.
let enMemoria: boolean | null = null

/** true si el jugador silenció el sonido. Por defecto suena (bajito). */
export function leerSilenciado(): boolean {
  try {
    const guardado = localStorage.getItem(CLAVE)
    if (guardado !== null) return guardado === 'silenciado'
  } catch {
    // Sin almacenamiento: queda lo que haya en memoria.
  }
  return enMemoria ?? false
}

export function guardarSilenciado(silenciado: boolean): void {
  enMemoria = silenciado
  try {
    localStorage.setItem(CLAVE, silenciado ? 'silenciado' : 'activado')
  } catch {
    // Sin almacenamiento: nos quedamos con la preferencia en memoria.
  }
}

export function olvidarPreferenciaDeSonido(): void {
  enMemoria = null
  try {
    localStorage.removeItem(CLAVE)
  } catch {
    // Nada que borrar.
  }
}
