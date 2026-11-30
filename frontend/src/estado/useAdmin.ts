import { useCallback, useEffect, useRef, useState } from 'react'
import * as cliente from '../api/cliente'
import { ErrorDeApi } from '../api/cliente'
import type { VistaEstadisticas, VistaJugador } from '../api/tipos'

/** Lo que se espera desde la última tecla antes de buscar. */
const PAUSA_DE_BUSQUEDA_MS = 300

const JUGADOR_INEXISTENTE = 'Ese jugador ya no existe.'
const ERROR_INESPERADO = 'Algo salió mal.'

interface Opciones {
  /** El servidor ya no reconoce la sesión: se sigue el camino general (volver al título con el aviso). */
  onSesionTerminada: () => void
}

interface Pagina {
  jugadores: VistaJugador[]
  haySiguiente: boolean
}

interface Consulta {
  buscar: string
  pagina: number
}

export type EstadoDeContrasena =
  | { tipo: 'inactivo' }
  | { tipo: 'enviando' }
  | { tipo: 'hecho'; apodo: string }
  | { tipo: 'fallo'; mensaje: string }

export interface Admin {
  /** Lo que hay escrito en el campo de búsqueda (la consulta se hace después de la pausa). */
  buscar: string
  /** Desde 0. */
  pagina: number
  /** null hasta que llega la primera página. */
  jugadores: VistaJugador[] | null
  haySiguiente: boolean
  /** Hay una lista pedida y sin respuesta. */
  cargando: boolean
  /** Un error de la lista, o del detalle, listo para mostrar. */
  error: string | null
  elegido: VistaJugador | null
  /** null mientras se piden las estadísticas del elegido. */
  estadisticas: VistaEstadisticas | null
  contrasena: EstadoDeContrasena
  cambiarBusqueda: (texto: string) => void
  irAPagina: (pagina: number) => void
  elegir: (jugador: VistaJugador) => void
  volverALaLista: () => void
  /** true si el servidor aceptó la contraseña. */
  reiniciarContrasena: (contrasena: string) => Promise<boolean>
}

function esSesionTerminada(e: unknown): boolean {
  return e instanceof ErrorDeApi && e.status === 401 && e.codigo === 'sin_sesion'
}

function esJugadorInexistente(e: unknown): boolean {
  return e instanceof ErrorDeApi && e.status === 404 && e.codigo === 'no_encontrado'
}

function mensajeDe(e: unknown): string {
  return e instanceof ErrorDeApi ? e.mensaje : ERROR_INESPERADO
}

/** El estado de la pantalla del administrador: la búsqueda paginada de jugadores y el detalle de uno. */
export function useAdmin({ onSesionTerminada }: Opciones): Admin {
  const [buscar, setBuscar] = useState('')
  // Lo que se pide de verdad: cambia al terminar la pausa, o al paginar. Cada objeto nuevo es un pedido nuevo.
  const [consulta, setConsulta] = useState<Consulta>({ buscar: '', pagina: 0 })
  const [pagina, setPagina] = useState<Pagina | null>(null)
  const [cargando, setCargando] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [elegido, setElegido] = useState<VistaJugador | null>(null)
  const [estadisticas, setEstadisticas] = useState<VistaEstadisticas | null>(null)
  const [contrasena, setContrasena] = useState<EstadoDeContrasena>({ tipo: 'inactivo' })

  // `onSesionTerminada` cambia de identidad en cada render y no debe repetir ningún pedido.
  const alTerminarLaSesion = useRef(onSesionTerminada)
  useEffect(() => {
    alTerminarLaSesion.current = onSesionTerminada
  })

  // Cada pedido lleva su número: solo el último de cada clase puede cambiar el estado (los demás llegaron tarde).
  const ultimaLista = useRef(0)
  const ultimoDetalle = useRef(0)
  const ultimaContrasena = useRef(0)
  const idElegido = useRef<string | null>(null)
  const temporizador = useRef<ReturnType<typeof setTimeout> | undefined>(undefined)

  useEffect(
    () => () => {
      clearTimeout(temporizador.current)
      ultimaLista.current++
      ultimoDetalle.current++
      ultimaContrasena.current++
    },
    [],
  )

  useEffect(() => {
    const numero = ++ultimaLista.current
    cliente.buscarJugadores(consulta.buscar, consulta.pagina).then(
      (respuesta) => {
        if (numero !== ultimaLista.current) return
        setPagina({ jugadores: respuesta.jugadores, haySiguiente: respuesta.haySiguiente })
        setCargando(false)
      },
      (e: unknown) => {
        if (numero !== ultimaLista.current) return
        setCargando(false)
        if (esSesionTerminada(e)) alTerminarLaSesion.current()
        else setError(mensajeDe(e))
      },
    )
  }, [consulta])

  // Cada cambio de la consulta es un pedido nuevo: la lista queda "cargando" desde que se decide, no desde el efecto.
  const pedirOtraVez = useCallback((cambio: (actual: Consulta) => Consulta) => {
    setCargando(true)
    setConsulta(cambio)
  }, [])

  const cambiarBusqueda = useCallback((texto: string) => {
    setBuscar(texto)
    setError(null)
    clearTimeout(temporizador.current)
    temporizador.current = setTimeout(
      () => pedirOtraVez(() => ({ buscar: texto.trim(), pagina: 0 })),
      PAUSA_DE_BUSQUEDA_MS,
    )
  }, [pedirOtraVez])

  const irAPagina = useCallback((numero: number) => {
    setError(null)
    pedirOtraVez((actual) => ({ buscar: actual.buscar, pagina: numero }))
  }, [pedirOtraVez])

  const volverALaLista = useCallback(() => {
    ultimoDetalle.current++
    ultimaContrasena.current++
    idElegido.current = null
    setElegido(null)
    setEstadisticas(null)
    setContrasena({ tipo: 'inactivo' })
    setError(null)
  }, [])

  // El jugador ya no existe: se avisa y se vuelve a la lista, pedida de nuevo para que no lo muestre.
  const jugadorInexistente = useCallback(() => {
    volverALaLista()
    setError(JUGADOR_INEXISTENTE)
    pedirOtraVez((actual) => ({ ...actual }))
  }, [volverALaLista, pedirOtraVez])

  const elegir = useCallback(
    (jugador: VistaJugador) => {
      const numero = ++ultimoDetalle.current
      ultimaContrasena.current++
      idElegido.current = jugador.id
      setElegido(jugador)
      setEstadisticas(null)
      setContrasena({ tipo: 'inactivo' })
      setError(null)
      cliente.verEstadisticasDe(jugador.id).then(
        (respuesta) => {
          if (numero === ultimoDetalle.current) setEstadisticas(respuesta)
        },
        (e: unknown) => {
          if (numero !== ultimoDetalle.current) return
          if (esSesionTerminada(e)) alTerminarLaSesion.current()
          else if (esJugadorInexistente(e)) jugadorInexistente()
          else setError(mensajeDe(e))
        },
      )
    },
    [jugadorInexistente],
  )

  const reiniciarContrasena = useCallback(
    async (nueva: string): Promise<boolean> => {
      const id = idElegido.current
      if (id === null) return false
      const numero = ++ultimaContrasena.current
      const apodo = elegido?.apodo ?? ''
      setContrasena({ tipo: 'enviando' })
      try {
        await cliente.reiniciarContrasena(id, nueva)
      } catch (e) {
        if (numero !== ultimaContrasena.current) return false
        if (esSesionTerminada(e)) alTerminarLaSesion.current()
        else if (esJugadorInexistente(e)) jugadorInexistente()
        else setContrasena({ tipo: 'fallo', mensaje: mensajeDe(e) })
        return false
      }
      if (numero !== ultimaContrasena.current) return true
      setContrasena({ tipo: 'hecho', apodo })
      return true
    },
    [elegido, jugadorInexistente],
  )

  return {
    buscar,
    pagina: consulta.pagina,
    jugadores: pagina?.jugadores ?? null,
    haySiguiente: pagina?.haySiguiente ?? false,
    cargando,
    error,
    elegido,
    estadisticas,
    contrasena,
    cambiarBusqueda,
    irAPagina,
    elegir,
    volverALaLista,
    reiniciarContrasena,
  }
}
