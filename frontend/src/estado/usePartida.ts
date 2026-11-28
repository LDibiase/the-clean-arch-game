import { useCallback, useEffect, useRef, useState } from 'react'
import * as cliente from '../api/cliente'
import { ErrorDeApi } from '../api/cliente'
import type { Camino, VistaPartida, VistaRonda } from '../api/tipos'

export interface Acciones {
  registrar: (apodo: string) => Promise<boolean>
  /** true si el servidor aceptó el pedido (y la partida ya trae el combate nuevo). */
  iniciarCombate: (enemigoId: string) => Promise<boolean>
  /**
   * `ronda` es la del combate que se muestra. `alEnviar` se llama solo si el pedido sale de verdad (no si
   * hay otro en vuelo).
   */
  lanzarHechizo: (ronda: number, hechizoId: string, alEnviar?: () => void) => Promise<void>
  elegirCamino: (camino: Camino) => Promise<boolean>
  bajar: () => Promise<boolean>
  cerrarRonda: () => void
  /** Vuelve a pedir la partida al servidor. */
  reintentar: () => Promise<void>
}

export interface EstadoPartida {
  /** null mientras el jugador no se registró. */
  partida: VistaPartida | null
  /** La partida tal como la devolvió la última carga exitosa (no la de las acciones). */
  partidaAlCargar: VistaPartida | null
  /** El último resultado de lanzar un hechizo, hasta que se llame a `cerrarRonda`. */
  ultimaRonda: VistaRonda | null
  /** Hay un pedido en vuelo: las acciones se ignoran hasta que termine. */
  cargando: boolean
  /** false hasta que termina la carga inicial (o un reintento): evita mostrar el título de más. */
  listo: boolean
  error: ErrorDeApi | null
  acciones: Acciones
}

function comoErrorDeApi(e: unknown): ErrorDeApi {
  return e instanceof ErrorDeApi ? e : new ErrorDeApi(0, 'sin_conexion', 'Algo salió mal.')
}

/**
 * La partida cambió en el servidor desde que el cliente la vio: un 409, o un 404 `no_encontrado`
 * en una acción (el recurso ya no está). En una acción ambos se tratan igual: aviso en la misma
 * pantalla y recarga. Solo el 404 sin cuerpo de error del servidor (URL mal configurada) o los
 * fallos de conexión reemplazan la pantalla entera.
 */
export function esPartidaDesactualizada(error: ErrorDeApi): boolean {
  return error.status === 409 || (error.status === 404 && error.codigo === 'no_encontrado')
}

const LA_PARTIDA_CAMBIO = 'La partida cambió; te la mostramos como está ahora.'

/**
 * El texto que ve el jugador. Si la partida cambió en el servidor, uno propio: el `mensaje` de un 409 o de un 404 es
 * para quien depura y puede nombrar ids internos. Del servidor se muestra el rechazo del apodo (`datos_invalidos`);
 * los demás errores que llegan a la pantalla traen un texto armado para el jugador (el de este cliente sin conexión,
 * o el genérico del servidor ante un fallo suyo).
 */
export function mensajeParaElJugador(error: ErrorDeApi): string {
  return esPartidaDesactualizada(error) ? LA_PARTIDA_CAMBIO : error.mensaje
}

export function usePartida(): EstadoPartida {
  const [partida, setPartida] = useState<VistaPartida | null>(null)
  const [ultimaRonda, setUltimaRonda] = useState<VistaRonda | null>(null)
  const [cargando, setCargando] = useState(true)
  const [listo, setListo] = useState(false)
  const [partidaAlCargar, setPartidaAlCargar] = useState<VistaPartida | null>(null)
  const [error, setError] = useState<ErrorDeApi | null>(null)
  const enVuelo = useRef(false)

  // Ejecuta un pedido a la vez; si hay otro en vuelo, ignora este.
  const ejecutar = useCallback(async (pedido: () => Promise<void>): Promise<boolean> => {
    if (enVuelo.current) return false
    enVuelo.current = true
    setCargando(true)
    setError(null)
    try {
      await pedido()
      return true
    } catch (e) {
      const errorDeApi = comoErrorDeApi(e)
      setError(errorDeApi)
      if (esPartidaDesactualizada(errorDeApi)) {
        // La partida cambió en el servidor: la mostramos como está ahora.
        try {
          setPartida(await cliente.verPartida())
        } catch (eRecarga) {
          const errorDeRecarga = comoErrorDeApi(eRecarga)
          if (errorDeRecarga.status === 404 && errorDeRecarga.codigo === 'no_encontrado') {
            // La partida ya no existe en el servidor: no queda nada que mostrar salvo el título, ni
            // siquiera el resultado de una ronda que quedó a la vista.
            setPartida(null)
            setPartidaAlCargar(null)
            setUltimaRonda(null)
            setError(null)
          } else {
            setError(errorDeRecarga)
          }
        }
      }
      return false
    } finally {
      enVuelo.current = false
      setCargando(false)
    }
  }, [])

  const cargar = useCallback(async () => {
    if (enVuelo.current) return
    setListo(false)
    await ejecutar(async () => {
      try {
        const cargada = await cliente.verPartida()
        setPartida(cargada)
        setPartidaAlCargar(cargada)
      } catch (e) {
        // Un jugador sin registrar no tiene partida: es el estado inicial normal. Un 404 sin el
        // cuerpo de error del servidor (por ejemplo, una URL de API mal configurada) no lo es.
        if (e instanceof ErrorDeApi && e.status === 404 && e.codigo === 'no_encontrado') {
          setPartida(null)
        } else {
          throw e
        }
      } finally {
        setListo(true)
      }
    })
  }, [ejecutar])

  useEffect(() => {
    void cargar()
  }, [cargar])

  const conPartida = (pedido: () => Promise<VistaPartida>) =>
    ejecutar(async () => {
      setPartida(await pedido())
    })

  const acciones: Acciones = {
    registrar: (apodo) => conPartida(() => cliente.registrar(apodo)),
    iniciarCombate: (enemigoId) => conPartida(() => cliente.iniciarCombate(enemigoId)),
    elegirCamino: (camino) => conPartida(() => cliente.elegirCamino(camino)),
    bajar: () => conPartida(() => cliente.bajar()),
    lanzarHechizo: async (ronda, hechizoId, alEnviar) => {
      await ejecutar(async () => {
        alEnviar?.()
        const resultado = await cliente.lanzarHechizo(ronda, hechizoId)
        setUltimaRonda(resultado)
        setPartida(resultado.partida)
      })
    },
    cerrarRonda: () => setUltimaRonda(null),
    reintentar: cargar,
  }

  return { partida, partidaAlCargar, ultimaRonda, cargando, listo, error, acciones }
}
