import { useCallback, useEffect, useRef, useState } from 'react'
import * as cliente from '../api/cliente'
import { ErrorDeApi } from '../api/cliente'
import type { Camino, Rol, VistaPartida, VistaRonda, VistaSesion } from '../api/tipos'
import { guardarToken, leerToken, olvidarSesion } from './sesion'

export interface Acciones {
  /** Crea la cuenta y abre la sesión. true si el servidor la aceptó. */
  registrar: (apodo: string, contrasena: string) => Promise<boolean>
  /** Abre la sesión de una cuenta que ya existe. true si el servidor la aceptó. */
  entrar: (apodo: string, contrasena: string) => Promise<boolean>
  /** Cierra la sesión en el servidor y la olvida acá, aunque el servidor no responda. */
  cerrarSesion: () => Promise<void>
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
  /** Otra parte de la app se enteró de que el servidor ya no reconoce la sesión: se olvida, igual que ante un 401 propio. */
  sesionTerminada: () => void
}

export interface EstadoPartida {
  /** null mientras no hay una sesión de jugador abierta. */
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
  /** null si no hay sesión; 'ADMIN' es una sesión de administración, que no tiene partida. */
  rol: Rol | null
  /** Un aviso que no es un error de un pedido (la sesión terminó), hasta que el jugador envíe el formulario. */
  aviso: string | null
  acciones: Acciones
}

function comoErrorDeApi(e: unknown): ErrorDeApi {
  return e instanceof ErrorDeApi ? e : new ErrorDeApi(0, 'sin_conexion', 'Algo salió mal.')
}

/** El servidor no reconoce el token: no hay sesión, o venció. Es distinto de credenciales equivocadas al entrar. */
function esSesionTerminada(error: ErrorDeApi): boolean {
  return error.status === 401 && error.codigo === 'sin_sesion'
}

/** Un administrador pidió una ruta de jugador: la sesión es válida, pero no tiene partida. */
function esSesionDeAdmin(error: ErrorDeApi): boolean {
  return error.status === 403 && error.codigo === 'prohibido'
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

const LA_SESION_TERMINO = 'Tu sesión terminó. Volvé a entrar.'
const LA_PARTIDA_CAMBIO = 'La partida cambió; te la mostramos como está ahora.'

/**
 * El texto que ve el jugador. Si la partida cambió en el servidor, uno propio: el `mensaje` de un 409 o de un 404 es
 * para quien depura y puede nombrar ids internos. Del servidor se muestra el rechazo de los datos del formulario (`datos_invalidos`), el de las credenciales
 * (`credenciales_invalidas`) y el de demasiados intentos (`demasiados_pedidos`); los demás errores que llegan a la pantalla traen un texto armado para el jugador (el de este cliente sin conexión,
 * o el genérico del servidor ante un fallo suyo).
 */
export function mensajeParaElJugador(error: ErrorDeApi): string {
  return esPartidaDesactualizada(error) ? LA_PARTIDA_CAMBIO : error.mensaje
}

export function usePartida(): EstadoPartida {
  const [partida, setPartida] = useState<VistaPartida | null>(null)
  const [ultimaRonda, setUltimaRonda] = useState<VistaRonda | null>(null)
  // Sin token no hay nada que pedir: se muestra el título de entrada, sin pasar por "Cargando...".
  const [haySesion] = useState(() => leerToken() !== null)
  const [cargando, setCargando] = useState(haySesion)
  const [listo, setListo] = useState(!haySesion)
  const [rol, setRol] = useState<Rol | null>(null)
  const [aviso, setAviso] = useState<string | null>(null)
  const [partidaAlCargar, setPartidaAlCargar] = useState<VistaPartida | null>(null)
  const [error, setError] = useState<ErrorDeApi | null>(null)
  const enVuelo = useRef(false)

  // El servidor ya no reconoce la sesión: se olvida todo lo de ella, sin reintentar nada.
  const terminarSesion = useCallback(() => {
    olvidarSesion()
    setPartida(null)
    setPartidaAlCargar(null)
    setUltimaRonda(null)
    setRol(null)
    setError(null)
    setAviso(LA_SESION_TERMINO)
  }, [])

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
      if (esSesionTerminada(errorDeApi)) {
        terminarSesion()
        return false
      }
      setError(errorDeApi)
      if (esPartidaDesactualizada(errorDeApi)) {
        // La partida cambió en el servidor: la mostramos como está ahora.
        try {
          setPartida(await cliente.verPartida())
        } catch (eRecarga) {
          const errorDeRecarga = comoErrorDeApi(eRecarga)
          if (esSesionTerminada(errorDeRecarga)) {
            terminarSesion()
          } else if (errorDeRecarga.status === 404 && errorDeRecarga.codigo === 'no_encontrado') {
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
  }, [terminarSesion])

  const cargar = useCallback(async () => {
    if (enVuelo.current) return
    setListo(false)
    await ejecutar(async () => {
      try {
        const cargada = await cliente.verPartida()
        setPartida(cargada)
        setPartidaAlCargar(cargada)
        setRol('JUGADOR')
      } catch (e) {
        if (e instanceof ErrorDeApi && esSesionDeAdmin(e)) {
          // Es la sesión de un administrador: no tiene partida, y no es un error.
          setPartida(null)
          setRol('ADMIN')
        } else {
          throw e
        }
      } finally {
        setListo(true)
      }
    })
  }, [ejecutar])

  useEffect(() => {
    // Sin token no hay nada que cargar: el estado inicial ya es el del título.
    if (haySesion) void cargar()
  }, [cargar, haySesion])

  const conPartida = (pedido: () => Promise<VistaPartida>) =>
    ejecutar(async () => {
      setPartida(await pedido())
    })

  const abrirSesion = (pedido: () => Promise<VistaSesion>) =>
    ejecutar(async () => {
      setAviso(null)
      const sesion = await pedido()
      guardarToken(sesion.token)
      setRol(sesion.rol)
      setPartida(sesion.partida)
      setPartidaAlCargar(sesion.partida)
      setUltimaRonda(null)
    })

  const cerrarSesion = async () => {
    // Como cualquier acción: con otro pedido en vuelo se ignora, y mientras dura su DELETE no empieza ninguna otra.
    if (enVuelo.current) return
    enVuelo.current = true
    setCargando(true)
    try {
      await cliente.cerrarSesion()
    } catch {
      // Si el servidor no responde, la sesión se olvida igual acá: lo que importa es que el jugador salga.
    } finally {
      enVuelo.current = false
    }
    olvidarSesion()
    setPartida(null)
    setPartidaAlCargar(null)
    setUltimaRonda(null)
    setRol(null)
    setError(null)
    setAviso(null)
    setCargando(false)
  }

  // Sin token no hay nada que pedir: reintentar solo limpia el error (un pedido sin token daría un 401 falso).
  const reintentar = async () => {
    if (leerToken() === null) {
      setError(null)
      setListo(true)
      return
    }
    await cargar()
  }

  const acciones: Acciones = {
    registrar: (apodo, contrasena) => abrirSesion(() => cliente.registrar(apodo, contrasena)),
    entrar: (apodo, contrasena) => abrirSesion(() => cliente.entrar(apodo, contrasena)),
    cerrarSesion,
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
    reintentar,
    sesionTerminada: terminarSesion,
  }

  return { partida, partidaAlCargar, ultimaRonda, cargando, listo, error, rol, aviso, acciones }
}
