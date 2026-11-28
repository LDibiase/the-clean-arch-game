import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { respuestaError, respuestaJson, simularFetch } from '../test/ayudas'
import { fabricaCombate, partidaContraElMonolito } from '../test/fabricas'
import { cuerpoDeLlamada, llamadas, montarApp } from '../test/montarApp'

describe('PantallaElegirCamino', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  async function conElegirCamino() {
    montarApp(fetchMock, partidaContraElMonolito())
    await screen.findByRole('heading', { level: 1, name: /El Monolito/ })
    return userEvent.setup()
  }

  it('un_combate_ESPERANDO_CAMINO_muestra_la_eleccion_con_el_foco_en_el_titulo', async () => {
    await conElegirCamino()

    expect(screen.getAllByRole('heading', { level: 1 })).toHaveLength(1)
    await waitFor(() => expect(screen.getByRole('heading', { level: 1 })).toHaveFocus())
    expect(screen.getByText('vida 6 de 14')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Enfrentar' })).not.toBeInTheDocument()
  })

  it('lleva_el_numero_de_su_calabozo_y_al_jefe_en_su_retrato_de_combate', async () => {
    await conElegirCamino()

    expect(screen.getByRole('main')).toHaveAttribute('data-calabozo', '6')
    const retrato = screen.getByRole('img', { name: 'El Monolito' }).parentElement
    expect(retrato).toHaveClass('retrato', 'retrato--combate', 'retrato--jefe')
  })

  it('el_foco_va_al_titulo_sin_bajar_la_pagina_y_se_ve_el_principio', async () => {
    const enfocar = vi.spyOn(HTMLElement.prototype, 'focus')
    const desplazar = vi.spyOn(Element.prototype, 'scrollIntoView')

    await conElegirCamino()

    // El foco llega con el efecto que corre después de dibujar el título.
    const titulo = screen.getByRole('heading', { level: 1 })
    await waitFor(() => expect(titulo).toHaveFocus())
    expect(enfocar.mock.calls[enfocar.mock.contexts.indexOf(titulo)]).toEqual([{ preventScroll: true }])
    expect(desplazar.mock.contexts).toContain(screen.getByRole('main'))
  })

  it('las_dos_tarjetas_tienen_la_misma_estructura_y_ninguna_es_recomendada', async () => {
    await conElegirCamino()

    const tarjetas = screen.getAllByRole('listitem')
    expect(tarjetas).toHaveLength(2)
    expect(within(tarjetas[0]).getByRole('heading', { level: 2, name: 'Estrangular' })).toBeInTheDocument()
    expect(within(tarjetas[1]).getByRole('heading', { level: 2, name: 'Refactorizar desde adentro' })).toBeInTheDocument()
    for (const tarjeta of tarjetas) {
      expect(within(tarjeta).getAllByRole('heading')).toHaveLength(1)
      expect(within(tarjeta).getByText(/Qué es:/)).toBeInTheDocument()
      expect(within(tarjeta).getByText(/Qué cuesta:/)).toBeInTheDocument()
      expect(within(tarjeta).getAllByRole('button')).toHaveLength(1)
      expect(tarjeta).toHaveClass('camino')
    }
    expect(document.body).not.toHaveTextContent(/recomend|mejor|ideal|conviene/i)
  })

  it('elegir_camino_envia_la_eleccion', async () => {
    const usuario = await conElegirCamino()
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaContraElMonolito(fabricaCombate({ enemigoId: 'c6-monolito' }))))

    await usuario.click(screen.getByRole('button', { name: 'Elegir Refactorizar desde adentro' }))

    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'POST /api/combates/actual/camino'])
    expect(cuerpoDeLlamada(fetchMock, 1)).toEqual({ camino: 'REFACTOR_INTERNO' })
    const primero = await screen.findByRole('button', { name: /Mover la consulta/ })
    await waitFor(() => expect(primero).toBeEnabled())
    expect(primero).toHaveFocus()
  })

  it('elegir_estrangular_envia_ESTRANGULAR', async () => {
    const usuario = await conElegirCamino()
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaContraElMonolito(fabricaCombate({ enemigoId: 'c6-monolito' }))))

    await usuario.click(screen.getByRole('button', { name: 'Elegir Estrangular' }))

    expect(cuerpoDeLlamada(fetchMock, 1)).toEqual({ camino: 'ESTRANGULAR' })
  })

  it('un_error_al_elegir_se_avisa_en_la_misma_pantalla', async () => {
    const usuario = await conElegirCamino()
    fetchMock.mockResolvedValueOnce(respuestaError(409, 'conflicto', 'El combate no espera un camino'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaContraElMonolito()))

    await usuario.click(screen.getByRole('button', { name: 'Elegir Estrangular' }))

    // El mensaje del servidor es para quien depura: el jugador ve un texto propio.
    expect(await screen.findByRole('alert')).toHaveTextContent('La partida cambió; te la mostramos como está ahora.')
    expect(screen.queryByText(/El combate no espera un camino/)).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Elegir Estrangular' })).toBeEnabled()
  })
})
