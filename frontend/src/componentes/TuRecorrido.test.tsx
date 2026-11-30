import { render, screen, waitFor, within } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { conSesion, respuestaError, respuestaJson, simularFetch } from '../test/ayudas'
import { fabricaConteo, fabricaEstadisticas } from '../test/fabricas'
import { llamadas } from '../test/montarApp'
import { TuRecorrido } from './TuRecorrido'

describe('TuRecorrido', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    conSesion()
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('mientras_carga_avisa_con_un_estado', () => {
    fetchMock.mockReturnValue(new Promise(() => {}))

    render(<TuRecorrido onSesionTerminada={() => {}} />)

    expect(screen.getByRole('status')).toHaveTextContent('Cargando tu recorrido…')
    expect(screen.getByRole('heading', { level: 2, name: 'Tu recorrido' })).toBeInTheDocument()
  })

  it('pide_las_estadisticas_con_el_token_de_la_sesion', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaEstadisticas()))

    render(<TuRecorrido onSesionTerminada={() => {}} />)
    await screen.findByText('Hechizos lanzados')

    expect(llamadas(fetchMock)).toEqual(['GET /api/partida/estadisticas'])
    expect(new Headers(fetchMock.mock.calls[0][1]!.headers).get('Authorization')).toBe('Bearer token-de-prueba')
  })

  it('muestra_los_totales_y_los_combates_perdidos', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaEstadisticas()))

    render(<TuRecorrido onSesionTerminada={() => {}} />)
    await screen.findByText('Hechizos lanzados')

    const totales = within(screen.getByText('Hechizos lanzados').closest('dl')!)
    const valor = (rotulo: string) => totales.getByText(rotulo).closest('div')!.querySelector('dd')!.textContent
    expect(valor('Hechizos lanzados')).toBe('20')
    expect(valor('Críticos')).toBe('10')
    expect(valor('Parciales')).toBe('6')
    expect(valor('Errores')).toBe('4')
    expect(valor('Críticos sobre el total')).toBe('50 %')
    expect(valor('Combates perdidos')).toBe('3')
    expect(screen.queryByRole('status')).not.toBeInTheDocument()
  })

  it('muestra_una_fila_por_calabozo_y_los_sin_rondas_en_cero', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaEstadisticas()))

    render(<TuRecorrido onSesionTerminada={() => {}} />)
    const tabla = await screen.findByRole('table', { name: 'Por calabozo' })

    expect(within(tabla).getAllByRole('columnheader').map((c) => c.textContent)).toEqual([
      'Calabozo',
      'Lanzados',
      'Críticos',
      'Parciales',
      'Errores',
    ])
    const filas = within(tabla).getAllByRole('row').slice(1)
    expect(filas).toHaveLength(6)
    const celdas = filas.map((f) => [...f.querySelectorAll('th, td')].map((c) => c.textContent))
    expect(celdas).toEqual([
      ['1', '12', '6', '4', '2'],
      ['2', '8', '4', '2', '2'],
      ['3', '0', '0', '0', '0'],
      ['4', '0', '0', '0', '0'],
      ['5', '0', '0', '0', '0'],
      ['6', '0', '0', '0', '0'],
    ])
    expect(within(filas[0]).getByRole('rowheader')).toHaveTextContent('1')
  })

  it('con_todo_en_cero_muestra_ceros_y_cero_por_ciento', async () => {
    fetchMock.mockResolvedValueOnce(
      respuestaJson(
        200,
        fabricaEstadisticas({
          total: fabricaConteo(),
          porCalabozo: Array.from({ length: 6 }, () => fabricaConteo()),
          combatesPerdidos: 0,
          primeraJugada: null,
          ultimaJugada: null,
        }),
      ),
    )

    render(<TuRecorrido onSesionTerminada={() => {}} />)
    await screen.findByText('Críticos sobre el total')

    const totales = within(screen.getByText('Hechizos lanzados').closest('dl')!)
    expect(totales.getByText('Críticos sobre el total').closest('div')!.querySelector('dd')).toHaveTextContent('0 %')
    expect(totales.getByText('Combates perdidos').closest('div')!.querySelector('dd')).toHaveTextContent('0')
  })

  it('si_falla_muestra_solo_un_texto_suave', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(500, 'error_interno', 'Algo salió mal'))
    const sesionTerminada = vi.fn()

    render(<TuRecorrido onSesionTerminada={sesionTerminada} />)

    expect(await screen.findByText('No pudimos cargar tu recorrido.')).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
    expect(screen.queryByRole('status')).not.toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
    expect(sesionTerminada).not.toHaveBeenCalled()
  })

  it('si_no_hay_red_muestra_el_texto_suave', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))

    render(<TuRecorrido onSesionTerminada={() => {}} />)

    expect(await screen.findByText('No pudimos cargar tu recorrido.')).toBeInTheDocument()
  })

  it('un_401_sin_sesion_avisa_que_la_sesion_termino', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(401, 'sin_sesion', 'Tu sesión terminó'))
    const sesionTerminada = vi.fn()

    render(<TuRecorrido onSesionTerminada={sesionTerminada} />)

    await waitFor(() => expect(sesionTerminada).toHaveBeenCalledTimes(1))
  })

  it('un_401_con_otro_codigo_no_termina_la_sesion', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(401, 'credenciales_invalidas', 'No'))
    const sesionTerminada = vi.fn()

    render(<TuRecorrido onSesionTerminada={sesionTerminada} />)

    expect(await screen.findByText('No pudimos cargar tu recorrido.')).toBeInTheDocument()
    expect(sesionTerminada).not.toHaveBeenCalled()
  })

  it('una_respuesta_que_llega_tras_desmontar_se_ignora', async () => {
    let responder!: (r: Response) => void
    fetchMock.mockReturnValueOnce(new Promise<Response>((resolver) => (responder = resolver)))
    const sesionTerminada = vi.fn()
    const errores = vi.spyOn(console, 'error').mockImplementation(() => {})

    const { unmount } = render(<TuRecorrido onSesionTerminada={sesionTerminada} />)
    unmount()
    responder(respuestaError(401, 'sin_sesion', 'Tu sesión terminó'))
    await new Promise((r) => setTimeout(r, 0))

    expect(sesionTerminada).not.toHaveBeenCalled()
    expect(errores).not.toHaveBeenCalled()
    errores.mockRestore()
  })
})
