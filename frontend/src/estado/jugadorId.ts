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

// crypto.randomUUID solo existe en contextos seguros (https o localhost); probando desde un
// celular por http://IP-de-la-red-local falta, así que armamos un UUID v4 con getRandomValues.
function generarUuid(): string {
  if (typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  bytes[6] = (bytes[6] & 0x0f) | 0x40 // versión 4
  bytes[8] = (bytes[8] & 0x3f) | 0x80 // variante RFC 4122
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, '0')).join('')
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`
}

/** Devuelve el id del jugador (UUID en minúsculas); lo crea si hace falta. */
export function obtenerJugadorId(): string {
  const guardado = leerGuardado()
  if (guardado !== null && UUID_CANONICO.test(guardado)) {
    return guardado
  }
  enMemoria ??= generarUuid()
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
