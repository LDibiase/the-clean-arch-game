const CLAVE = 'cag.sesion'
const CLAVE_VIEJA = 'cag.jugadorId'

// Si localStorage no se puede usar (modo privado), el token vive solo en memoria.
let enMemoria: string | null = null

// Antes el navegador se identificaba con un id propio; ahora hay cuentas, y esa clave ya no sirve.
try {
  localStorage.removeItem(CLAVE_VIEJA)
} catch {
  // Sin almacenamiento: no hay nada que borrar.
}

/** El token de la sesión abierta, o null si no hay ninguna. Si no se pudo guardar, el de memoria. */
export function leerToken(): string | null {
  try {
    return localStorage.getItem(CLAVE) ?? enMemoria
  } catch {
    return enMemoria
  }
}

export function guardarToken(token: string): void {
  enMemoria = token
  try {
    localStorage.setItem(CLAVE, token)
  } catch {
    // Sin almacenamiento: nos quedamos con el token en memoria.
  }
}

export function olvidarSesion(): void {
  enMemoria = null
  try {
    localStorage.removeItem(CLAVE)
  } catch {
    // Nada que borrar.
  }
}
