const CLAVE = 'cag.jugadorId'
const UUID_CANONICO = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/

// Si localStorage no se puede usar (modo privado), el id vive solo en memoria.
let enMemoria: string | null = null

function leerGuardado(): string | null {
  try {
    return localStorage.getItem(CLAVE)
  } catch {
    return null
  }
}

function guardar(id: string): void {
  try {
    localStorage.setItem(CLAVE, id)
  } catch {
    // Sin almacenamiento: nos quedamos con el id en memoria.
  }
}

/** Devuelve el id del jugador (UUID en minúsculas); lo crea si hace falta. */
export function obtenerJugadorId(): string {
  const guardado = leerGuardado()
  if (guardado !== null && UUID_CANONICO.test(guardado)) {
    return guardado
  }
  enMemoria ??= crypto.randomUUID()
  guardar(enMemoria)
  return enMemoria
}

export function olvidarJugador(): void {
  enMemoria = null
  try {
    localStorage.removeItem(CLAVE)
  } catch {
    // Nada que borrar.
  }
}
