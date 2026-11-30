import { act, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { VistaJugador } from '../api/tipos'
import { conSesion, respuestaError, respuestaJson, simularFetch } from '../test/ayudas'
import { fabricaEstadisticas } from '../test/fabricas'
import { cuerpoDeLlamada, llamadas } from '../test/montarApp'
import { PantallaAdmin } from './PantallaAdmin'

function jugador(parcial: Partial<VistaJugador> = {}): VistaJugador {
  return {
    id: 'j-1',
    apodo: 'Ana',
    calabozoActual: 3,
    terminada: false,
    porcentajeDeCriticos: 45,
    ultimaJugada: '2026-11-02T10:00:00Z',
    ...parcial,
  }
}

function pagina(jugadores: VistaJugador[], numero = 0, haySiguiente = false) {
  return respuestaJson(200, { jugadores, pagina: numero, haySiguiente })
}

const fecha = (iso: string) => new Date(iso).toLocaleDateString('es-AR', { day: '2-digit', month: '2-digit', year: 'numeric' })

const fechaYHora = (iso: string) =>
  new Date(iso).toLocaleString('es-AR', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' })

/** Cada rótulo de las listas de datos de la pantalla con su valor, en el orden en que aparecen. */
function datos(): [string, string][] {
  return Array.from(document.querySelectorAll('dt')).map((dt) => [dt.textContent ?? '', dt.nextElementSibling?.textContent ?? ''])
}

describe('PantallaAdmin', () => {
  let fetchMock: ReturnType<typeof simularFetch>
  let alCerrarSesion: ReturnType<typeof vi.fn<() => void>>
  let alTerminarLaSesion: ReturnType<typeof vi.fn<() => void>>

  beforeEach(() => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    conSesion()
    fetchMock = simularFetch()
    alCerrarSesion = vi.fn<() => void>()
    alTerminarLaSesion = vi.fn<() => void>()
  })

  afterEach(() => {
    vi.useRealTimers()
    vi.unstubAllGlobals()
  })

  function montar(enviando = false) {
    const usuario = userEvent.setup({ advanceTimers: vi.advanceTimersByTime })
    render(<PantallaAdmin enviando={enviando} onCerrarSesion={alCerrarSesion} onSesionTerminada={alTerminarLaSesion} />)
    return usuario
  }

  async function pasar(ms: number) {
    await act(async () => {
      await vi.advanceTimersByTimeAsync(ms)
    })
  }

  it('al_abrir_pide_la_lista_con_el_token_y_la_muestra_en_una_tabla', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador(), jugador({ id: 'j-2', apodo: 'Beto', terminada: true, ultimaJugada: null })]))

    montar()
    const tabla = await screen.findByRole('table', { name: 'Jugadores' })

    expect(llamadas(fetchMock)).toEqual(['GET /api/admin/jugadores'])
    const url = new URL(String(fetchMock.mock.calls[0][0]))
    expect(url.searchParams.get('buscar')).toBe('')
    expect(url.searchParams.get('pagina')).toBe('0')
    expect(new Headers(fetchMock.mock.calls[0][1]!.headers).get('Authorization')).toBe('Bearer token-de-prueba')
    expect(screen.getByRole('heading', { level: 1, name: 'Administración' })).toBeInTheDocument()
    const cabeceras = within(tabla).getAllByRole('columnheader').map((c) => c.textContent)
    expect(cabeceras).toEqual(['Apodo', 'Calabozo', 'Terminó', 'Críticos', 'Última jugada'])
    const filas = within(tabla).getAllByRole('row').slice(1)
    expect(within(filas[0]).getAllByRole('cell').map((c) => c.textContent)).toEqual(['3', 'no', '45 %', fecha('2026-11-02T10:00:00Z')])
    expect(within(filas[0]).getByRole('button', { name: 'Ana' })).toBeInTheDocument()
    expect(within(filas[1]).getAllByRole('cell').map((c) => c.textContent)).toEqual(['3', 'sí', '45 %', '—'])
  })

  it('buscar_pide_una_sola_vez_pasada_la_pausa_con_el_texto_codificado', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador()]))
    const usuario = montar()
    await screen.findByRole('table')
    fetchMock.mockResolvedValueOnce(pagina([jugador({ apodo: 'Ñu & co' })]))

    await usuario.type(screen.getByLabelText('Buscar por apodo'), ' Ñu & co ')
    await pasar(250)
    expect(fetchMock).toHaveBeenCalledTimes(1)
    await pasar(100)

    await screen.findByRole('button', { name: 'Ñu & co' })
    expect(fetchMock).toHaveBeenCalledTimes(2)
    const pedida = String(fetchMock.mock.calls[1][0])
    expect(pedida).toContain('buscar=%C3%91u%20%26%20co')
    expect(pedida).toContain('pagina=0')
  })

  it('descarta_la_respuesta_vieja_que_llega_despues_de_la_nueva', async () => {
    let resolverVieja: (r: Response) => void = () => {}
    fetchMock.mockResolvedValueOnce(pagina([jugador({ apodo: 'Inicial' })]))
    const usuario = montar()
    await screen.findByRole('table')
    fetchMock.mockReturnValueOnce(new Promise<Response>((r) => (resolverVieja = r)))
    fetchMock.mockResolvedValueOnce(pagina([jugador({ apodo: 'Nueva' })]))
    const campo = screen.getByLabelText('Buscar por apodo')

    await usuario.type(campo, 'a')
    await pasar(300)
    await usuario.type(campo, 'b')
    await pasar(300)
    await screen.findByRole('button', { name: 'Nueva' })
    await act(async () => resolverVieja(pagina([jugador({ apodo: 'Vieja' })])))

    expect(screen.queryByRole('button', { name: 'Vieja' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Nueva' })).toBeInTheDocument()
  })

  it('la_paginacion_pide_la_pagina_siguiente_y_la_anterior_con_los_botones_que_corresponden', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador({ apodo: 'Uno' })], 0, true))
    const usuario = montar()
    await screen.findByRole('button', { name: 'Uno' })
    expect(screen.getByText('Página 1')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Anterior' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Siguiente' })).toBeEnabled()

    fetchMock.mockResolvedValueOnce(pagina([jugador({ apodo: 'Dos' })], 1, false))
    await usuario.click(screen.getByRole('button', { name: 'Siguiente' }))
    await screen.findByRole('button', { name: 'Dos' })

    expect(String(fetchMock.mock.calls[1][0])).toContain('pagina=1')
    expect(screen.getByText('Página 2')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Siguiente' })).toBeDisabled()
    fetchMock.mockResolvedValueOnce(pagina([jugador({ apodo: 'Uno' })], 0, true))
    await usuario.click(screen.getByRole('button', { name: 'Anterior' }))
    await screen.findByRole('button', { name: 'Uno' })
    expect(String(fetchMock.mock.calls[2][0])).toContain('pagina=0')
  })

  it('con_la_lista_vacia_avisa_que_no_hay_jugadores', async () => {
    fetchMock.mockResolvedValueOnce(pagina([]))

    montar()

    expect(await screen.findByText('No hay jugadores con ese apodo.')).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('elegir_un_jugador_muestra_su_detalle_y_volver_regresa_a_la_misma_busqueda', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador()]))
    const usuario = montar()
    await screen.findByRole('table')
    fetchMock.mockResolvedValueOnce(pagina([jugador()]))
    await usuario.type(screen.getByLabelText('Buscar por apodo'), 'an')
    await pasar(300)
    await screen.findByRole('table')
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaEstadisticas()))

    await usuario.click(screen.getByRole('button', { name: 'Ana' }))

    expect(await screen.findByRole('heading', { level: 2, name: 'Ana' })).toBeInTheDocument()
    expect(llamadas(fetchMock)[2]).toBe('GET /api/admin/jugadores/j-1/estadisticas')
    expect(await screen.findByText('Hechizos lanzados')).toBeInTheDocument()
    expect(screen.queryByRole('table', { name: 'Jugadores' })).not.toBeInTheDocument()

    await usuario.click(screen.getByRole('button', { name: 'Volver a la lista' }))

    expect(screen.getByRole('table', { name: 'Jugadores' })).toBeInTheDocument()
    expect(screen.getByLabelText('Buscar por apodo')).toHaveValue('an')
    expect(fetchMock).toHaveBeenCalledTimes(3)
  })

  it('el_detalle_muestra_arriba_del_resumen_el_calabozo_si_termino_el_camino_y_la_primera_y_ultima_jugada', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador()]))
    const usuario = montar()
    const ana = await screen.findByRole('button', { name: 'Ana' })
    fetchMock.mockResolvedValueOnce(
      respuestaJson(
        200,
        fabricaEstadisticas({
          calabozoActual: 6,
          terminada: true,
          caminoElegido: 'REFACTOR_INTERNO',
          primeraJugada: '2026-11-01T10:05:00Z',
          ultimaJugada: '2026-11-02T18:30:00Z',
        }),
      ),
    )

    await usuario.click(ana)
    await screen.findByText('Hechizos lanzados')

    expect(datos().slice(0, 6)).toEqual([
      ['Calabozo actual', '6'],
      ['Terminó', 'sí'],
      // El mismo nombre que el juego le da al camino en la elección y en el final.
      ['Camino elegido', 'Refactorizar desde adentro'],
      ['Primera jugada', fechaYHora('2026-11-01T10:05:00Z')],
      ['Última jugada', fechaYHora('2026-11-02T18:30:00Z')],
      ['Hechizos lanzados', '20'],
    ])
    // Fecha y hora, no solo la fecha.
    expect(datos()[3][1]).toMatch(/^\d{2}\/\d{2}\/\d{4},? \d{2}:\d{2}/)
  })

  it('en_el_detalle_sin_camino_ni_jugadas_registradas_muestra_rayas', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador()]))
    const usuario = montar()
    const ana = await screen.findByRole('button', { name: 'Ana' })
    fetchMock.mockResolvedValueOnce(
      respuestaJson(
        200,
        fabricaEstadisticas({ calabozoActual: 1, terminada: false, caminoElegido: null, primeraJugada: null, ultimaJugada: null }),
      ),
    )

    await usuario.click(ana)
    await screen.findByText('Hechizos lanzados')

    expect(datos().slice(0, 5)).toEqual([
      ['Calabozo actual', '1'],
      ['Terminó', 'no'],
      ['Camino elegido', '—'],
      ['Primera jugada', '—'],
      ['Última jugada', '—'],
    ])
  })

  it('reiniciar_la_contrasena_la_envia_confirma_con_el_apodo_y_vacia_el_campo', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador()]))
    const usuario = montar()
    const ana = await screen.findByRole('button', { name: 'Ana' })
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaEstadisticas()))
    await usuario.click(ana)
    await screen.findByText('Hechizos lanzados')
    const campo = screen.getByLabelText('Contraseña temporal')
    expect(campo).toHaveAttribute('type', 'password')
    expect(campo).toHaveAttribute('autocomplete', 'new-password')
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }))

    await usuario.type(campo, 'temporal123')
    await usuario.click(screen.getByRole('button', { name: 'Guardar' }))

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Listo. Pasale la contraseña nueva a Ana; sus sesiones abiertas se cerraron.',
    )
    expect(llamadas(fetchMock)[2]).toBe('POST /api/admin/jugadores/j-1/contrasena')
    expect(cuerpoDeLlamada(fetchMock, 2)).toEqual({ contrasena: 'temporal123' })
    expect(campo).toHaveValue('')
  })

  it('con_una_contrasena_de_7_caracteres_el_boton_guardar_esta_deshabilitado', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador()]))
    const usuario = montar()
    const ana = await screen.findByRole('button', { name: 'Ana' })
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaEstadisticas()))
    await usuario.click(ana)
    const campo = await screen.findByLabelText('Contraseña temporal')

    await usuario.type(campo, '1234567')
    expect(screen.getByRole('button', { name: 'Guardar' })).toBeDisabled()
    await usuario.type(campo, '8')
    expect(screen.getByRole('button', { name: 'Guardar' })).toBeEnabled()
  })

  it('un_error_del_servidor_al_guardar_se_muestra_y_no_borra_lo_escrito', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador()]))
    const usuario = montar()
    const ana = await screen.findByRole('button', { name: 'Ana' })
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaEstadisticas()))
    await usuario.click(ana)
    const campo = await screen.findByLabelText('Contraseña temporal')
    fetchMock.mockResolvedValueOnce(respuestaError(400, 'datos_invalidos', 'La contraseña debe tener entre 8 y 64 caracteres'))

    await usuario.type(campo, 'temporal123')
    await usuario.click(screen.getByRole('button', { name: 'Guardar' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('La contraseña debe tener entre 8 y 64 caracteres')
    expect(campo).toHaveValue('temporal123')
  })

  it('si_el_jugador_ya_no_existe_al_pedir_su_detalle_avisa_y_vuelve_a_la_lista', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador()]))
    const usuario = montar()
    const ana = await screen.findByRole('button', { name: 'Ana' })
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No existe el jugador j-1'))
    fetchMock.mockResolvedValueOnce(pagina([]))
    await usuario.click(ana)

    expect(await screen.findByRole('alert')).toHaveTextContent('Ese jugador ya no existe.')
    expect(await screen.findByText('No hay jugadores con ese apodo.')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { level: 2, name: 'Ana' })).not.toBeInTheDocument()
  })

  it('un_401_al_pedir_la_lista_avisa_que_la_sesion_termino', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(401, 'sin_sesion', 'Sesión vencida'))

    montar()

    await waitFor(() => expect(alTerminarLaSesion).toHaveBeenCalledTimes(1))
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('un_429_muestra_el_mensaje_del_servidor', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(429, 'demasiados_pedidos', 'Demasiados pedidos. Esperá un momento.'))

    montar()

    expect(await screen.findByRole('alert')).toHaveTextContent('Demasiados pedidos. Esperá un momento.')
  })

  it('cerrar_sesion_llama_a_la_accion_y_se_deshabilita_mientras_se_envia', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador()]))
    const usuario = montar()
    await screen.findByRole('table')

    await usuario.click(screen.getByRole('button', { name: 'Cerrar sesión' }))

    expect(alCerrarSesion).toHaveBeenCalledTimes(1)
  })

  it('con_enviando_el_boton_cerrar_sesion_esta_deshabilitado', async () => {
    fetchMock.mockResolvedValueOnce(pagina([jugador()]))

    montar(true)
    await screen.findByRole('table')

    expect(screen.getByRole('button', { name: 'Cerrar sesión' })).toBeDisabled()
  })
})
