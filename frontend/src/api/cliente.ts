import { obtenerJugadorId } from '../estado/jugadorId'
import type { Camino, VistaPartida, VistaRonda } from './tipos'

const URL_POR_DEFECTO = 'http://localhost:8080'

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

async function pedir<T>(metodo: 'GET' | 'POST', ruta: string, cuerpo?: object): Promise<T> {
  const headers: Record<string, string> = {
    Accept: 'application/json',
    'X-Jugador-Id': obtenerJugadorId(),
  }
  if (cuerpo !== undefined) {
    headers['Content-Type'] = 'application/json'
  }

  let respuesta: Response
  let texto: string
  try {
    respuesta = await fetch(`${urlBase()}${ruta}`, {
      method: metodo,
      headers,
      body: cuerpo === undefined ? undefined : JSON.stringify(cuerpo),
    })
    texto = await respuesta.text()
  } catch {
    throw new ErrorDeApi(0, 'sin_conexion', 'No pudimos comunicarnos con el servidor.')
  }

  const json = parsear(texto)
  if (!respuesta.ok) {
    if (esCuerpoDeError(json)) {
      throw new ErrorDeApi(respuesta.status, json.error, json.mensaje)
    }
    throw new ErrorDeApi(respuesta.status, 'respuesta_invalida', 'El servidor respondió algo inesperado.')
  }
  if (json === undefined) {
    throw new ErrorDeApi(respuesta.status, 'respuesta_invalida', 'El servidor respondió algo inesperado.')
  }
  return json as T
}

export function registrar(apodo: string): Promise<VistaPartida> {
  return pedir('POST', '/api/jugadores', { apodo })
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
