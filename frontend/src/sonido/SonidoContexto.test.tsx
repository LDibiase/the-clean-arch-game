import { act, fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { StrictMode, useEffect } from 'react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { BotonDeSonido } from '../componentes/BotonDeSonido'
import { ContextoFalso, fabricaFalsa, notasDe } from '../test/audioFalso'
import { motorEspia } from '../test/motorEspia'
import { crearMotor, type Motor } from './motor'
import { olvidarPreferenciaDeSonido } from './preferencia'
import { SonidoProvider } from './SonidoContexto'
import type { Tema } from './tipos'
import { useSonido } from './useSonido'

const SALA_2: Tema = { clave: 'sala', calabozo: 2 }

/** Una pantalla cualquiera que pide su tema, como hace la app. */
function Pantalla({ tema = SALA_2 }: { tema?: Tema }) {
  const sonido = useSonido()
  useEffect(() => {
    sonido.tema(tema)
  }, [sonido, tema])
  return <p>Pantalla</p>
}

function montar(motor: Motor) {
  return render(
    <SonidoProvider motor={motor}>
      <Pantalla />
      <BotonDeSonido />
    </SonidoProvider>,
  )
}

function ocultarPestana(oculta: boolean) {
  Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => (oculta ? 'hidden' : 'visible') })
  act(() => {
    document.dispatchEvent(new Event('visibilitychange'))
  })
}

describe('SonidoProvider', () => {
  beforeEach(() => {
    olvidarPreferenciaDeSonido()
  })

  afterEach(() => {
    vi.useRealTimers()
    vi.restoreAllMocks()
    vi.unstubAllGlobals()
    Reflect.deleteProperty(document, 'visibilityState')
  })

  describe('primer gesto', () => {
    it('no_crea_el_contexto_hasta_un_gesto_y_el_primero_arranca_el_tema_pedido', () => {
      const fabrica = fabricaFalsa()
      montar(crearMotor(fabrica))
      expect(fabrica.llamadas).toBe(0)

      fireEvent.keyDown(document.body, { key: 'a' })

      expect(fabrica.llamadas).toBe(1)
      expect(notasDe(fabrica.contexto).length).toBeGreaterThan(0)
    })

    it.each([
      ['un clic', (destino: Element) => fireEvent.click(destino)],
      ['un toque', (destino: Element) => fireEvent.touchEnd(destino)],
      ['un botón del mouse', (destino: Element) => fireEvent.mouseDown(destino)],
    ])('%s_tambien_es_un_gesto', (_, gesto) => {
      const fabrica = fabricaFalsa()
      montar(crearMotor(fabrica))

      gesto(screen.getByText('Pantalla'))

      expect(fabrica.llamadas).toBe(1)
    })

    it('escape_no_es_un_gesto_que_habilite_el_audio', () => {
      const fabrica = fabricaFalsa()
      montar(crearMotor(fabrica))

      fireEvent.keyDown(document.body, { key: 'Escape' })

      expect(fabrica.llamadas).toBe(0)
    })

    it('si_el_navegador_dice_que_no_hay_activacion_del_usuario_espera_otro_gesto', () => {
      const fabrica = fabricaFalsa()
      vi.stubGlobal('navigator', { ...navigator, userActivation: { isActive: false } })
      montar(crearMotor(fabrica))

      fireEvent.keyDown(document.body, { key: 'a' })

      expect(fabrica.llamadas).toBe(0)
    })

    it('al_desmontar_cierra_el_contexto_y_deja_de_escuchar_gestos', () => {
      const fabrica = fabricaFalsa()
      const { unmount } = montar(crearMotor(fabrica))
      fireEvent.keyDown(document.body, { key: 'a' })

      unmount()
      fireEvent.keyDown(document.body, { key: 'a' })

      expect(fabrica.contexto.llamadas.at(-1)).toBe('close')
      expect(fabrica.llamadas).toBe(1)
    })
  })

  describe('bajo StrictMode', () => {
    /** Instala un AudioContext falso que cuenta cuántas veces se construye. */
    function instalarAudioContext() {
      const contexto = new ContextoFalso()
      const construcciones = vi.fn()
      vi.stubGlobal(
        'AudioContext',
        vi.fn(function () {
          construcciones()
          return contexto
        }),
      )
      return { contexto, construcciones }
    }

    function montarEstricto() {
      return render(
        <StrictMode>
          <SonidoProvider>
            <Pantalla />
            <BotonDeSonido />
          </SonidoProvider>
        </StrictMode>,
      )
    }

    it('el_doble_montaje_deja_un_solo_contexto_una_sola_musica_y_un_solo_juego_de_listeners', () => {
      const { contexto, construcciones } = instalarAudioContext()
      const agregados = vi.spyOn(window, 'addEventListener')
      const quitados = vi.spyOn(window, 'removeEventListener')
      const agregadosDoc = vi.spyOn(document, 'addEventListener')
      const quitadosDoc = vi.spyOn(document, 'removeEventListener')
      montarEstricto()

      // Cada tipo de gesto queda escuchado exactamente una vez: lo agregado menos lo quitado.
      for (const tipo of ['keydown', 'mousedown', 'pointerup', 'touchend', 'click']) {
        const agregado = agregados.mock.calls.filter(([nombre]) => nombre === tipo).length
        const quitado = quitados.mock.calls.filter(([nombre]) => nombre === tipo).length
        expect(agregado - quitado, tipo).toBe(1)
      }
      const agregadoVisibilidad = agregadosDoc.mock.calls.filter(([nombre]) => nombre === 'visibilitychange').length
      const quitadoVisibilidad = quitadosDoc.mock.calls.filter(([nombre]) => nombre === 'visibilitychange').length
      expect(agregadoVisibilidad - quitadoVisibilidad).toBe(1)
      expect(construcciones).not.toHaveBeenCalled()

      fireEvent.keyDown(document.body, { key: 'a' })

      expect(construcciones).toHaveBeenCalledTimes(1)
      const notas = notasDe(contexto)
      expect(notas.length).toBeGreaterThan(0)
      expect(new Set(notas.map((nota) => nota.bus)).size).toBe(1)
    })

    it('suena_lo_mismo_que_sin_StrictMode_no_dos_musicas', () => {
      const normal = instalarAudioContext()
      const { unmount } = render(
        <SonidoProvider>
          <Pantalla />
        </SonidoProvider>,
      )
      fireEvent.keyDown(document.body, { key: 'a' })
      const esperadas = normal.contexto.fuentes.length
      unmount()
      vi.unstubAllGlobals()

      const estricto = instalarAudioContext()
      montarEstricto()
      fireEvent.keyDown(document.body, { key: 'a' })

      expect(esperadas).toBeGreaterThan(0)
      expect(estricto.contexto.fuentes).toHaveLength(esperadas)
    })
  })

  describe('preferencia', () => {
    it('arranca_con_sonido_y_al_silenciar_lo_guarda_en_cag_sonido_y_lo_recuerda_al_volver', async () => {
      const usuario = userEvent.setup()
      const { unmount } = montar(motorEspia())
      expect(screen.getByRole('button', { name: 'Sonido', pressed: true })).toBeInTheDocument()

      await usuario.click(screen.getByRole('button', { name: 'Sonido', pressed: true }))
      expect(localStorage.getItem('cag.sonido')).toBe('silenciado')
      unmount()
      const motor = motorEspia()
      montar(motor)

      expect(screen.getByRole('button', { name: 'Sonido', pressed: false })).toBeInTheDocument()
      expect(motor.silenciar).toHaveBeenLastCalledWith(true)
    })

    it('con_un_localStorage_que_lanza_la_preferencia_sigue_en_memoria_entre_montajes', async () => {
      vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
        throw new DOMException('bloqueado', 'SecurityError')
      })
      vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
        throw new DOMException('bloqueado', 'SecurityError')
      })
      const usuario = userEvent.setup()
      const { unmount } = montar(motorEspia())

      await usuario.click(screen.getByRole('button', { name: 'Sonido', pressed: true }))
      unmount()
      montar(motorEspia())

      expect(screen.getByRole('button', { name: 'Sonido', pressed: false })).toBeInTheDocument()
    })

    it('silenciar_como_primer_gesto_no_crea_el_contexto_y_volver_a_activarlo_arranca_el_tema', async () => {
      const usuario = userEvent.setup()
      const fabrica = fabricaFalsa()
      montar(crearMotor(fabrica))

      await usuario.click(screen.getByRole('button', { name: 'Sonido', pressed: true }))
      expect(fabrica.llamadas).toBe(0)
      await usuario.click(screen.getByRole('button', { name: 'Sonido', pressed: false }))

      expect(fabrica.llamadas).toBe(1)
      expect(notasDe(fabrica.contexto).length).toBeGreaterThan(0)
    })

    it('guardado_como_silenciado_un_gesto_no_crea_nada_y_activarlo_retoma_el_tema_de_la_pantalla', async () => {
      localStorage.setItem('cag.sonido', 'silenciado')
      const usuario = userEvent.setup()
      const fabrica = fabricaFalsa()
      montar(crearMotor(fabrica))

      fireEvent.keyDown(document.body, { key: 'a' })
      await usuario.click(screen.getByText('Pantalla'))
      expect(fabrica.llamadas).toBe(0)
      expect(fabrica.contexto.fuentes).toHaveLength(0)

      await usuario.click(screen.getByRole('button', { name: 'Sonido', pressed: false }))

      expect(fabrica.llamadas).toBe(1)
      expect(notasDe(fabrica.contexto).length).toBeGreaterThan(0)
    })
  })

  describe('pestaña oculta', () => {
    it('ocultar_la_pestana_pausa_el_motor_y_mostrarla_lo_retoma', () => {
      const motor = motorEspia()
      montar(motor)

      ocultarPestana(true)
      expect(motor.pausar).toHaveBeenLastCalledWith(true)
      ocultarPestana(false)
      expect(motor.pausar).toHaveBeenLastCalledWith(false)
    })

    it('con_el_motor_de_verdad_se_suspende_oculta_y_se_reanuda_visible', () => {
      vi.useFakeTimers()
      const contexto = new ContextoFalso()
      const fabrica = fabricaFalsa(contexto)
      montar(crearMotor(fabrica))
      fireEvent.keyDown(document.body, { key: 'a' })

      ocultarPestana(true)
      act(() => {
        vi.advanceTimersByTime(1000)
      })
      expect(contexto.llamadas.at(-1)).toBe('suspend')
      const antes = contexto.fuentes.length
      contexto.avanzar(300)
      act(() => {
        vi.advanceTimersByTime(5000)
      })
      expect(contexto.fuentes).toHaveLength(antes)

      ocultarPestana(false)

      expect(contexto.llamadas.at(-1)).toBe('resume')
      for (const fuente of contexto.fuentes.slice(antes)) expect(fuente.inicio).toBeGreaterThanOrEqual(contexto.currentTime)
    })

    it('si_la_pagina_se_abre_oculta_no_suena_hasta_que_se_ve', () => {
      Object.defineProperty(document, 'visibilityState', { configurable: true, get: () => 'hidden' })
      const motor = motorEspia()

      montar(motor)

      expect(motor.pausar).toHaveBeenLastCalledWith(true)
    })
  })

  describe('sin Web Audio', () => {
    it('sin_proveedor_no_hay_sonido_ni_boton', () => {
      render(<BotonDeSonido />)

      expect(screen.queryByRole('button')).not.toBeInTheDocument()
    })

    it('sin_AudioContext_no_hay_boton', () => {
      montar(crearMotor(null))

      expect(screen.queryByRole('button')).not.toBeInTheDocument()
    })

    it('si_al_primer_gesto_no_se_puede_crear_el_contexto_el_boton_desaparece_sin_errores', () => {
      const consola = [vi.spyOn(console, 'error'), vi.spyOn(console, 'warn')]
      montar(
        crearMotor(() => {
          throw new Error('no se pudo')
        }),
      )
      expect(screen.getByRole('button', { name: 'Sonido', pressed: true })).toBeInTheDocument()

      fireEvent.keyDown(document.body, { key: 'a' })

      expect(screen.queryByRole('button')).not.toBeInTheDocument()
      for (const espia of consola) expect(espia).not.toHaveBeenCalled()
    })
  })
})
