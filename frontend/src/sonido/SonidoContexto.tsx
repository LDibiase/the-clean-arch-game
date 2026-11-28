import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { crearMotor, type Motor } from './motor'
import { guardarSilenciado, leerSilenciado } from './preferencia'
import type { Efecto, Tema } from './tipos'
import { ATRIBUTO_DEL_BOTON, ContextoDeSonido, type Sonido } from './useSonido'

/**
 * Los eventos que cuentan como gesto del jugador: los que habilitan el audio en los navegadores. Un
 * `pointerdown` de un toque, por ejemplo, todavía no lo hace, y crear el contexto ahí dejaría un aviso en la
 * consola.
 */
const GESTOS = ['keydown', 'mousedown', 'pointerup', 'touchend', 'click'] as const
const OPCIONES: AddEventListenerOptions = { capture: true, passive: true }

function habilitaElAudio(evento: Event): boolean {
  if (evento instanceof KeyboardEvent && evento.key === 'Escape') return false
  // El botón de sonido se ocupa solo: tocarlo para silenciar no tiene que arrancar la música antes.
  if (evento.target instanceof Element && evento.target.closest(`[${ATRIBUTO_DEL_BOTON}]`)) return false
  const activacion = (navigator as Navigator & { userActivation?: { isActive: boolean } }).userActivation
  return activacion === undefined || activacion.isActive
}

interface Props {
  /** Si falta, el motor del navegador (sin Web Audio, uno que no suena). */
  motor?: Motor
  children: ReactNode
}

/**
 * Da el sonido a la app. No crea nada que suene hasta el primer gesto del jugador; recuerda si silenció el
 * sonido (`cag.sonido`) y apaga todo mientras la pestaña está oculta.
 */
export function SonidoProvider({ motor: inyectado, children }: Props) {
  const [motor] = useState(() => inyectado ?? crearMotor())
  const [disponible, setDisponible] = useState(() => motor.disponible)
  const [silenciado, setSilenciado] = useState(leerSilenciado)
  const silenciadoActual = useRef(silenciado)

  useEffect(() => {
    motor.silenciar(silenciadoActual.current)
    const dejarDeEscuchar = motor.suscribir(() => setDisponible(motor.disponible))
    const alGesto = (evento: Event) => {
      if (habilitaElAudio(evento)) motor.iniciar()
    }
    const alCambiarLaVisibilidad = () => motor.pausar(document.visibilityState === 'hidden')
    alCambiarLaVisibilidad()
    for (const tipo of GESTOS) window.addEventListener(tipo, alGesto, OPCIONES)
    document.addEventListener('visibilitychange', alCambiarLaVisibilidad)
    return () => {
      for (const tipo of GESTOS) window.removeEventListener(tipo, alGesto, OPCIONES)
      document.removeEventListener('visibilitychange', alCambiarLaVisibilidad)
      dejarDeEscuchar()
      motor.detener()
    }
  }, [motor])

  const alternar = useCallback(() => {
    const nuevo = !silenciadoActual.current
    silenciadoActual.current = nuevo
    guardarSilenciado(nuevo)
    setSilenciado(nuevo)
    motor.silenciar(nuevo)
    // Activar el sonido es un gesto: si todavía no sonaba nada, la música de la pantalla arranca ahora.
    if (!nuevo) motor.iniciar()
  }, [motor])
  const tema = useCallback((nuevo: Tema) => motor.tocarTema(nuevo), [motor])
  const efecto = useCallback((nuevo: Efecto) => motor.tocarEfecto(nuevo), [motor])

  const valor = useMemo<Sonido>(
    () => ({ disponible, silenciado, alternar, tema, efecto }),
    [disponible, silenciado, alternar, tema, efecto],
  )
  return <ContextoDeSonido.Provider value={valor}>{children}</ContextoDeSonido.Provider>
}
