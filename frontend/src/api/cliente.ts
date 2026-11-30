import { leerToken } from '../estado/sesion'
import type { Camino, VistaEstadisticas, VistaPaginaDeJugadores, VistaPartida, VistaRonda, VistaSesion } from './tipos'

const URL_POR_DEFECTO = 'http://localhost:8080'

/** Un pedido que tarda más que esto se corta: sin límite, una conexión colgada dejaría "Cargando..." para siempre. */
const ESPERA_MAXIMA_MS = 15_000

/** Error de la API; `status` es 0 si ni siquiera hubo respuesta (falló la red). */
export class ErrorDeApi extends Error {
  readonly status: number
  readonly codigo: string
  readonly mensaje: string

  constructor(status: number, codigo: string, mensaje: string) {
    super(mensaje)
    this.name = 'ErrorDeApi'
    this.status = status
    this.codigo = codigo
    this.mensaje = mensaje
  }
}

function urlBase(): string {
  const configurada: string | undefined = import.meta.env.VITE_API_URL
  return (configurada || URL_POR_DEFECTO).replace(/\/+$/, '')
}

function parsear(texto: string): unknown {
  try {
    return JSON.parse(texto)
  } catch {
    return undefined
  }
}

function esCuerpoDeError(valor: unknown): valor is { error: string; mensaje: string } {
  return (
    typeof valor === 'object' &&
    valor !== null &&
    typeof (valor as Record<string, unknown>).error === 'string' &&
    typeof (valor as Record<string, unknown>).mensaje === 'string'
  )
}

/**
 * La señal que corta un pedido que tarda más de `ms`, y cómo soltarla al terminar. `AbortSignal.timeout` falta en
 * navegadores viejos (Safari anterior a la 16): ahí hace lo mismo un `AbortController` con un temporizador.
 */
function conLimiteDeTiempo(ms: number): { signal: AbortSignal; soltar: () => void } {
  if (typeof AbortSignal.timeout === 'function') {
    return { signal: AbortSignal.timeout(ms), soltar: () => {} }
  }
  const controlador = new AbortController()
  const temporizador = setTimeout(() => controlador.abort(), ms)
  return { signal: controlador.signal, soltar: () => clearTimeout(temporizador) }
}

async function pedir<T>(metodo: 'GET' | 'POST' | 'DELETE', ruta: string, cuerpo?: object): Promise<T> {
  const headers: Record<string, string> = {
    Accept: 'application/json',
  }
  const token = leerToken()
  if (token !== null) {
    headers.Authorization = `Bearer ${token}`
  }
  if (cuerpo !== undefined) {
    headers['Content-Type'] = 'application/json'
  }

  let respuesta: Response
  let texto: string
  const limite = conLimiteDeTiempo(ESPERA_MAXIMA_MS)
  try {
    respuesta = await fetch(`${urlBase()}${ruta}`, {
      method: metodo,
      headers,
      body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo),
      signal: limite.signal,
    })
    texto = await respuesta.text()
  } catch {
    // Sin red, o el pedido se cortó por tardar demasiado: en los dos casos, "Reintentar".
    throw new ErrorDeApi(0, 'sin_conexion', 'No pudimos comunicarnos con el servidor.')
  } finally {
    limite.soltar()
  }

  const json = parsear(texto)
  if (!respuesta.ok) {
    if (esCuerpoDeError(json)) {
      throw new ErrorDeApi(respuesta.status, json.error, json.mensaje)
    }
    throw new ErrorDeApi(respuesta.status, 'respuesta_invalida', 'El servidor respondió algo inesperado.')
  }
  if (respuesta.status === 204) {
    return undefined as T
  }
  if (json === undefined) {
    throw new ErrorDeApi(respuesta.status, 'respuesta_invalida', 'El servidor respondió algo inesperado.')
  }
  return json as T
}

export function registrar(apodo: string, contrasena: string): Promise<VistaSesion> {
  return pedir('POST', '/api/jugadores', { apodo, contrasena })
}

export function entrar(apodo: string, contrasena: string): Promise<VistaSesion> {
  return pedir('POST', '/api/sesiones', { apodo, contrasena })
}

export function cerrarSesion(): Promise<void> {
  return pedir('DELETE', '/api/sesiones/actual')
}

export function verPartida(): Promise<VistaPartida> {
  return pedir('GET', '/api/partida')
}

export function iniciarCombate(enemigoId: string): Promise<VistaPartida> {
  return pedir('POST', '/api/combates', { enemigoId })
}

/** `ronda` es la del combate que el jugador tiene a la vista: así un pedido repetido no se juega dos veces. */
export function lanzarHechizo(ronda: number, hechizoId: string): Promise<VistaRonda> {
  return pedir('POST', '/api/combates/actual/hechizos', { ronda, hechizoId })
}

export function elegirCamino(camino: Camino): Promise<VistaPartida> {
  return pedir('POST', '/api/combates/actual/camino', { camino })
}

export function bajar(): Promise<VistaPartida> {
  return pedir('POST', '/api/partida/bajar')
}

export function verEstadisticas(): Promise<VistaEstadisticas> {
  return pedir('GET', '/api/partida/estadisticas')
}

/** Solo del administrador. `buscar` es parte del apodo, sin importar mayúsculas; vacío trae a todos. */
export function buscarJugadores(buscar: string, pagina: number): Promise<VistaPaginaDeJugadores> {
  return pedir('GET', `/api/admin/jugadores?buscar=${encodeURIComponent(buscar)}&pagina=${pagina}`)
}

/** Solo del administrador: las estadísticas de un jugador. */
export function verEstadisticasDe(id: string): Promise<VistaEstadisticas> {
  return pedir('GET', `/api/admin/jugadores/${encodeURIComponent(id)}/estadisticas`)
}

/** Solo del administrador: pone una contraseña temporal, que cierra las sesiones abiertas del jugador. */
export function reiniciarContrasena(id: string, contrasena: string): Promise<void> {
  return pedir('POST', `/api/admin/jugadores/${encodeURIComponent(id)}/contrasena`, { contrasena })
}
