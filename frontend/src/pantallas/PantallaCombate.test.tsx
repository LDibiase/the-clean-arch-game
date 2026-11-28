import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { Codigo } from '../componentes/Codigo'
import { PantallaCombate } from './PantallaCombate'
import { respuestaError, respuestaJson, simularFetch } from '../test/ayudas'
import {
  fabricaHechizos,
  fabricaRonda,
  fabricaSituacion,
  partidaEnCombate,
} from '../test/fabricas'
import type { VistaRonda } from '../api/tipos'
import { cuerpoDeLlamada, llamadas, montarApp } from '../test/montarApp'

const NOMBRES = fabricaHechizos().map((h) => h.nombre)

describe('PantallaCombate', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  async function conCombateEnCurso(parcial: Parameters<typeof partidaEnCombate>[0] = {}) {
    const usuario = userEvent.setup()
    montarApp(fetchMock, partidaEnCombate(parcial))
    await screen.findByRole('heading', { level: 1, name: 'Slime de SQL' })
    return usuario
  }

  async function lanzarPrimerHechizo(usuario: ReturnType<typeof userEvent.setup>, ronda = fabricaRonda()) {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, ronda))
    await usuario.click(screen.getByRole('button', { name: NOMBRES[0] }))
  }

  it('si_hay_un_combate_en_curso_muestra_el_combate_y_no_la_sala', async () => {
    await conCombateEnCurso()

    expect(screen.getByRole('img', { name: 'Slime de SQL' })).toBeInTheDocument()
    expect(screen.getByText('vida 4 de 4')).toBeInTheDocument()
    expect(screen.getByText('Corazones: 5 de 5')).toBeInTheDocument()
    expect(screen.getByText('Secretaría necesitaba la lista de alumnos de cada curso.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Enfrentar' })).not.toBeInTheDocument()
    expect(screen.queryByText(/Calabozo 1 de 6/)).not.toBeInTheDocument()
  })

  it('los_corazones_se_muestran_como_iconos_y_como_texto', async () => {
    await conCombateEnCurso({ corazones: 3 })

    expect(screen.getByText('Corazones: 3 de 5')).toBeInTheDocument()
    expect(document.querySelector('.corazones__iconos')).toHaveTextContent('♥ ♥ ♥ ♡ ♡')
    expect(document.querySelector('.corazones__iconos')).toHaveAttribute('aria-hidden', 'true')
  })

  it('muestra_el_codigo_dentro_de_pre_y_code', async () => {
    await conCombateEnCurso()

    const code = document.querySelector('pre > code')!
    expect(code).toHaveTextContent('public List<Map<String, Object>> alumnos(Long id) {')
    expect(code).toHaveTextContent('return jdbc.queryForList("SELECT 1", id);')
  })

  it('muestra_un_boton_por_hechizo_en_el_orden_recibido', async () => {
    await conCombateEnCurso()

    const botones = within(screen.getByRole('list', { name: 'Hechizos' })).getAllByRole('button')
    expect(botones.map((b) => b.textContent)).toEqual(NOMBRES)
  })

  it('al_aparecer_una_situacion_el_foco_va_al_primer_hechizo', async () => {
    await conCombateEnCurso()

    await waitFor(() => expect(screen.getByRole('button', { name: NOMBRES[0] })).toBeEnabled())
    expect(screen.getByRole('button', { name: NOMBRES[0] })).toHaveFocus()
  })

  it('tras_lanzar_muestra_el_resultado_y_oculta_los_hechizos_hasta_continuar', async () => {
    const siguiente = partidaEnCombate({ vidaEnemigo: 2, situacion: fabricaSituacion({ contexto: 'Segunda situación' }) })
    const usuario = await conCombateEnCurso()

    await lanzarPrimerHechizo(usuario, fabricaRonda({ partida: siguiente }))

    expect(await screen.findByRole('heading', { name: '¡Golpe crítico!' })).toBeInTheDocument()
    expect(screen.getByText('El controller ya no sabe que existe una tabla.')).toBeInTheDocument()
    expect(screen.queryByRole('list', { name: 'Hechizos' })).not.toBeInTheDocument()
    expect(screen.queryByText('Segunda situación')).not.toBeInTheDocument()
    expect(cuerpoDeLlamada(fetchMock, 1)).toEqual({ ronda: 0, hechizoId: 'c' })
    expect(llamadas(fetchMock)[1]).toBe('POST /api/combates/actual/hechizos')

    await usuario.click(screen.getByRole('button', { name: 'Continuar' }))

    expect(screen.getByText('Segunda situación')).toBeInTheDocument()
    expect(screen.getAllByRole('button').map((b) => b.textContent)).toEqual(NOMBRES)
    expect(screen.queryByRole('heading', { name: '¡Golpe crítico!' })).not.toBeInTheDocument()
  })

  it('al_lanzar_manda_la_ronda_del_combate_que_se_ve', async () => {
    const usuario = await conCombateEnCurso({ ronda: 7 })

    await lanzarPrimerHechizo(usuario, fabricaRonda({ partida: partidaEnCombate({ ronda: 8 }) }))

    await screen.findByRole('heading', { name: '¡Golpe crítico!' })
    expect(cuerpoDeLlamada(fetchMock, 1)).toEqual({ ronda: 7, hechizoId: 'c' })
    await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaRonda()))
    await usuario.click(screen.getByRole('button', { name: NOMBRES[1] }))
    expect(cuerpoDeLlamada(fetchMock, 2)).toEqual({ ronda: 8, hechizoId: 'a' })
  })

  it('tras_un_409_el_siguiente_lanzamiento_manda_la_ronda_de_la_partida_recargada', async () => {
    const usuario = await conCombateEnCurso({ ronda: 2 })
    // Otra pestaña ya jugó esta ronda: el servidor rechaza el pedido y la recarga trae la ronda vigente.
    fetchMock.mockResolvedValueOnce(respuestaError(409, 'regla_violada', 'Ese hechizo es de otra ronda'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate({ ronda: 3 })))
    await usuario.click(screen.getByRole('button', { name: NOMBRES[0] }))
    await screen.findByRole('alert')
    await waitFor(() => expect(screen.getByRole('button', { name: NOMBRES[0] })).toBeEnabled())

    await lanzarPrimerHechizo(usuario)

    expect(cuerpoDeLlamada(fetchMock, 1)).toEqual({ ronda: 2, hechizoId: 'c' })
    expect(cuerpoDeLlamada(fetchMock, 3)).toEqual({ ronda: 3, hechizoId: 'c' })
  })

  it('el_resultado_muestra_el_hechizo_lanzado_y_el_codigo_original_aunque_la_partida_traiga_otra_situacion', async () => {
    const siguiente = partidaEnCombate({
      vidaEnemigo: 2,
      situacion: fabricaSituacion({ contexto: 'Segunda situación', codigo: 'codigoDeLaSiguiente();' }),
    })
    const usuario = await conCombateEnCurso()

    await lanzarPrimerHechizo(usuario, fabricaRonda({ partida: siguiente }))

    await screen.findByRole('heading', { name: '¡Golpe crítico!' })
    expect(screen.getByText(`Tu hechizo: ${NOMBRES[0]}`)).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Antes' })).toBeInTheDocument()
    const bloques = document.querySelectorAll('pre > code')
    expect(bloques[0]).toHaveTextContent('return jdbc.queryForList("SELECT 1", id);')
    expect(screen.queryByText(/codigoDeLaSiguiente/)).not.toBeInTheDocument()

    await usuario.click(screen.getByRole('button', { name: 'Continuar' }))

    expect(screen.getByText(/codigoDeLaSiguiente/)).toBeInTheDocument()
    expect(screen.queryByText(/queryForList/)).not.toBeInTheDocument()
    expect(screen.queryByText(/Tu hechizo/)).not.toBeInTheDocument()
  })

  it('tras_un_error_el_resultado_conserva_el_codigo_original_y_no_tiene_Asi_queda', async () => {
    const usuario = await conCombateEnCurso()

    await lanzarPrimerHechizo(
      usuario,
      fabricaRonda({ efectividad: 'ERROR', danio: 0, codigoArreglado: null, partida: partidaEnCombate({ corazones: 4 }) }),
    )

    await screen.findByRole('heading', { name: '¡Fallaste!' })
    expect(screen.getByRole('heading', { name: 'Antes' })).toBeInTheDocument()
    expect(screen.getByText(/queryForList/)).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Así queda' })).not.toBeInTheDocument()
  })

  it('el_foco_pasa_al_titulo_del_resultado_y_luego_al_primer_hechizo', async () => {
    const usuario = await conCombateEnCurso()

    await lanzarPrimerHechizo(usuario)

    await waitFor(async () => expect(await screen.findByRole('heading', { name: '¡Golpe crítico!' })).toHaveFocus())

    await usuario.click(screen.getByRole('button', { name: 'Continuar' }))

    await waitFor(() => expect(screen.getByRole('button', { name: NOMBRES[0] })).toBeEnabled())
    expect(screen.getByRole('button', { name: NOMBRES[0] })).toHaveFocus()
  })

  it('la_vida_y_los_corazones_se_actualizan_al_mostrar_el_resultado', async () => {
    const usuario = await conCombateEnCurso()

    await lanzarPrimerHechizo(usuario, fabricaRonda({ partida: partidaEnCombate({ vidaEnemigo: 2, corazones: 4 }) }))

    await screen.findByRole('heading', { name: '¡Golpe crítico!' })
    expect(screen.getByText('vida 2 de 4')).toBeInTheDocument()
    expect(screen.getByText('Corazones: 4 de 5')).toBeInTheDocument()
  })

  it('el_dano_mostrado_es_el_de_VistaRonda_no_el_nominal_de_la_efectividad', async () => {
    const usuario = await conCombateEnCurso()

    await lanzarPrimerHechizo(usuario, fabricaRonda({ efectividad: 'CRITICO', danio: 1 }))

    expect(await screen.findByText('−1 de vida')).toBeInTheDocument()
    expect(screen.queryByText('−2 de vida')).not.toBeInTheDocument()
  })

  it('un_golpe_parcial_se_titula_y_muestra_su_dano', async () => {
    const usuario = await conCombateEnCurso()

    await lanzarPrimerHechizo(usuario, fabricaRonda({ efectividad: 'PARCIAL', danio: 1, codigoArreglado: 'parcial();' }))

    expect(await screen.findByRole('heading', { name: 'Golpe parcial' })).toBeInTheDocument()
    expect(screen.getByText('−1 de vida')).toBeInTheDocument()
  })

  it('un_critico_con_codigo_arreglado_lo_muestra_bajo_Asi_queda', async () => {
    const usuario = await conCombateEnCurso()

    await lanzarPrimerHechizo(usuario, fabricaRonda({ codigoArreglado: 'return listarAlumnos.ejecutar(id);' }))

    expect(await screen.findByRole('heading', { name: 'Así queda' })).toBeInTheDocument()
    const bloques = document.querySelectorAll('pre > code')
    expect(bloques).toHaveLength(2)
    expect(bloques[1]).toHaveTextContent('return listarAlumnos.ejecutar(id);')
  })

  it('un_error_pierde_un_corazon_y_no_muestra_Asi_queda', async () => {
    const usuario = await conCombateEnCurso()
    const ronda = fabricaRonda({
      efectividad: 'ERROR',
      danio: 0,
      codigoArreglado: null,
      explicacion: 'Mejoraste algo, pero el framework quedó adentro.',
      partida: partidaEnCombate({ corazones: 4 }),
    })

    await lanzarPrimerHechizo(usuario, ronda)

    expect(await screen.findByRole('heading', { name: '¡Fallaste!' })).toBeInTheDocument()
    expect(screen.getByText('Perdiste un corazón')).toBeInTheDocument()
    expect(screen.getByText('Mejoraste algo, pero el framework quedó adentro.')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Así queda' })).not.toBeInTheDocument()
    expect(screen.queryByText(/de vida$/)).not.toBeInTheDocument()
    expect(screen.getByText('Corazones: 4 de 5')).toBeInTheDocument()
  })

  it('los_botones_se_deshabilitan_mientras_se_envia', async () => {
    const usuario = await conCombateEnCurso()
    fetchMock.mockReturnValueOnce(new Promise<Response>(() => {}))

    await usuario.click(screen.getByRole('button', { name: NOMBRES[0] }))

    for (const nombre of NOMBRES) {
      expect(screen.getByRole('button', { name: nombre })).toBeDisabled()
    }
    await usuario.click(screen.getByRole('button', { name: NOMBRES[1] }))
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('error_409_muestra_el_mensaje_y_recarga_la_partida', async () => {
    const usuario = await conCombateEnCurso()
    fetchMock.mockResolvedValueOnce(respuestaError(409, 'regla_violada', 'Ese hechizo no está en esta situación'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate({ situacion: fabricaSituacion({ contexto: 'Situación recargada' }) })))

    await usuario.click(screen.getByRole('button', { name: NOMBRES[0] }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Ese hechizo no está en esta situación')
    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'POST /api/combates/actual/hechizos', 'GET /api/partida'])
    expect(screen.getByText('Situación recargada')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: NOMBRES[0] })).toBeEnabled()
  })

  it('el_error_desaparece_con_la_siguiente_accion_exitosa', async () => {
    const usuario = await conCombateEnCurso()
    fetchMock.mockResolvedValueOnce(respuestaError(409, 'conflicto', 'La partida cambió'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate()))
    await usuario.click(screen.getByRole('button', { name: NOMBRES[0] }))
    await screen.findByRole('alert')

    await lanzarPrimerHechizo(usuario)

    expect(await screen.findByRole('heading', { name: '¡Golpe crítico!' })).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('al_ganar_el_ultimo_golpe_se_muestra_primero_el_resultado_y_recien_al_continuar_el_final', async () => {
    const usuario = await conCombateEnCurso()
    const ganado = partidaEnCombate({ vidaEnemigo: 0, estado: 'GANADO', situacion: null })

    await lanzarPrimerHechizo(usuario, fabricaRonda({ partida: ganado }))

    expect(await screen.findByRole('heading', { name: '¡Golpe crítico!' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Volver a la sala' })).not.toBeInTheDocument()
    expect(screen.getByText('vida 0 de 4')).toBeInTheDocument()

    await usuario.click(screen.getByRole('button', { name: 'Continuar' }))

    await waitFor(() => expect(screen.getByRole('heading', { name: '¡Enemigo derrotado!' })).toHaveFocus())
    expect(screen.getByRole('button', { name: 'Volver a la sala' })).toBeInTheDocument()
  })

  it('ganado_ofrece_volver_a_la_sala_y_la_sala_se_muestra_sin_llamar_al_servidor', async () => {
    const usuario = userEvent.setup()
    montarApp(fetchMock, partidaEnCombate({ estado: 'GANADO', vidaEnemigo: 0, situacion: null }))

    await usuario.click(await screen.findByRole('button', { name: 'Volver a la sala' }))

    expect(screen.getByRole('heading', { level: 1, name: 'La Cripta del Controller' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Volver a la sala' })).not.toBeInTheDocument()
    expect(fetchMock).toHaveBeenCalledTimes(1)
  })

  it('perdido_ofrece_reintentar', async () => {
    const usuario = userEvent.setup()
    montarApp(fetchMock, partidaEnCombate({ estado: 'PERDIDO', corazones: 0, situacion: null }))
    await waitFor(async () => expect(await screen.findByRole('heading', { name: 'Te quedaste sin corazones' })).toHaveFocus())
    expect(screen.queryByRole('button', { name: 'Volver a la sala' })).not.toBeInTheDocument()
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate()))

    await usuario.click(screen.getByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('button', { name: NOMBRES[0] })).toBeInTheDocument()
    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'POST /api/combates'])
    expect(cuerpoDeLlamada(fetchMock, 1)).toEqual({ enemigoId: 'c1-slime-sql' })
    expect(screen.getByText('Corazones: 5 de 5')).toBeInTheDocument()
  })

  it('perder_el_ultimo_corazon_muestra_el_resultado_y_despues_reintentar', async () => {
    const usuario = await conCombateEnCurso({ corazones: 1 })
    const perdido = partidaEnCombate({ estado: 'PERDIDO', corazones: 0, situacion: null })

    await lanzarPrimerHechizo(usuario, fabricaRonda({ efectividad: 'ERROR', danio: 0, codigoArreglado: null, partida: perdido }))

    expect(await screen.findByRole('heading', { name: '¡Fallaste!' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Reintentar' })).not.toBeInTheDocument()

    await usuario.click(screen.getByRole('button', { name: 'Continuar' }))

    expect(screen.getByRole('button', { name: 'Reintentar' })).toBeInTheDocument()
  })

  it('el_foco_vuelve_al_primer_hechizo_cuando_cambia_el_orden_de_los_hechizos_de_la_situacion', async () => {
    const situacion = fabricaSituacion()
    const partida = partidaEnCombate({ situacion })
    const propiedades = {
      partida,
      combate: partida.combate!,
      ronda: null,
      lanzado: null,
      enviando: false,
      error: null,
      onLanzar: () => {},
      onContinuar: () => {},
      onReintentar: () => {},
      onVolver: () => {},
    }
    const { rerender } = render(<PantallaCombate {...propiedades} />)
    const [primero, segundo] = screen.getAllByRole('button')
    expect(primero).toHaveFocus()
    segundo.focus()

    const reordenada = { ...situacion, hechizos: [...situacion.hechizos].reverse() }
    const combate = { ...partida.combate!, situacion: reordenada }
    rerender(<PantallaCombate {...propiedades} combate={combate} partida={{ ...partida, combate }} />)

    expect(screen.getByRole('button', { name: reordenada.hechizos[0].nombre })).toHaveFocus()
  })

  it('si_los_hechizos_se_montan_con_un_pedido_en_vuelo_el_foco_llega_al_primero_cuando_se_habilitan', () => {
    const partida = partidaEnCombate()
    const propiedades = {
      partida,
      combate: partida.combate!,
      ronda: null,
      lanzado: null,
      enviando: true,
      error: null,
      onLanzar: () => {},
      onContinuar: () => {},
      onReintentar: () => {},
      onVolver: () => {},
    }
    const { rerender } = render(<PantallaCombate {...propiedades} />)
    expect(screen.getByRole('button', { name: NOMBRES[0] })).toBeDisabled()
    expect(screen.getByRole('button', { name: NOMBRES[0] })).not.toHaveFocus()

    rerender(<PantallaCombate {...propiedades} enviando={false} />)

    expect(screen.getByRole('button', { name: NOMBRES[0] })).toHaveFocus()
  })

  it('la_activacion_por_teclado_sigue_funcionando_en_un_hechizo', async () => {
    const usuario = await conCombateEnCurso()
    await waitFor(() => expect(screen.getByRole('button', { name: NOMBRES[0] })).toBeEnabled())
    expect(screen.getByRole('button', { name: NOMBRES[0] })).toHaveFocus()
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaRonda()))

    await usuario.keyboard('{Enter}')

    expect(await screen.findByRole('heading', { name: '¡Golpe crítico!' })).toBeInTheDocument()
    await usuario.tab()
    await usuario.keyboard('{Enter}')
    expect(screen.queryByRole('heading', { name: '¡Golpe crítico!' })).not.toBeInTheDocument()
  })

  it('un_doble_clic_en_Continuar_tras_ganar_no_cierra_la_victoria_sin_leerla', async () => {
    const usuario = await conCombateEnCurso()
    const ganado = partidaEnCombate({ vidaEnemigo: 0, estado: 'GANADO', situacion: null })
    await lanzarPrimerHechizo(usuario, fabricaRonda({ partida: ganado }))
    await usuario.click(await screen.findByRole('button', { name: 'Continuar' }))

    fireEvent.click(screen.getByRole('button', { name: 'Volver a la sala' }), { detail: 2 })

    expect(screen.getByRole('heading', { name: '¡Enemigo derrotado!' })).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Volver a la sala' }))
    expect(screen.getByRole('heading', { level: 1, name: 'La Cripta del Controller' })).toBeInTheDocument()
  })

  it('un_doble_clic_en_Continuar_tras_perder_no_inicia_otro_combate', async () => {
    const usuario = await conCombateEnCurso({ corazones: 1 })
    const perdido = partidaEnCombate({ estado: 'PERDIDO', corazones: 0, situacion: null })
    await lanzarPrimerHechizo(usuario, fabricaRonda({ efectividad: 'ERROR', danio: 0, codigoArreglado: null, partida: perdido }))
    await usuario.click(await screen.findByRole('button', { name: 'Continuar' }))

    fireEvent.click(screen.getByRole('button', { name: 'Reintentar' }), { detail: 2 })

    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'POST /api/combates/actual/hechizos'])
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate()))
    await usuario.tab()
    await usuario.keyboard('{Enter}')
    expect(llamadas(fetchMock)).toHaveLength(3)
  })

  it('un_doble_clic_en_Continuar_no_lanza_el_hechizo_que_aparece_en_ese_lugar', async () => {
    const usuario = await conCombateEnCurso()
    await lanzarPrimerHechizo(usuario)
    await usuario.click(await screen.findByRole('button', { name: 'Continuar' }))

    // El segundo clic del doble clic (detail 2) cae sobre el botón del hechizo recién montado.
    fireEvent.click(screen.getByRole('button', { name: NOMBRES[0] }), { detail: 2 })

    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'POST /api/combates/actual/hechizos'])
    await usuario.click(screen.getByRole('button', { name: NOMBRES[0] }))
    expect(llamadas(fetchMock)).toHaveLength(3)
  })

  it('un_doble_clic_en_un_hechizo_no_cierra_el_resultado_sin_leerlo', async () => {
    const usuario = await conCombateEnCurso()
    await lanzarPrimerHechizo(usuario)

    fireEvent.click(await screen.findByRole('button', { name: 'Continuar' }), { detail: 2 })

    expect(screen.getByRole('heading', { name: '¡Golpe crítico!' })).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
    expect(screen.queryByRole('heading', { name: '¡Golpe crítico!' })).not.toBeInTheDocument()
  })

  it('el_hechizo_se_recuerda_solo_para_el_pedido_que_sale', async () => {
    await conCombateEnCurso()
    let terminar!: (r: Response) => void
    fetchMock.mockReturnValueOnce(new Promise<Response>((resolver) => (terminar = resolver)))
    const botonA = screen.getByRole('button', { name: NOMBRES[0] })
    const botonB = screen.getByRole('button', { name: NOMBRES[1] })

    // Dos clics en el mismo instante, antes de que React deshabilite los botones.
    fireEvent.click(botonA)
    fireEvent.click(botonB)
    terminar(respuestaJson(200, fabricaRonda()))

    expect(await screen.findByText(`Tu hechizo: ${NOMBRES[0]}`)).toBeInTheDocument()
    expect(screen.queryByText(`Tu hechizo: ${NOMBRES[1]}`)).not.toBeInTheDocument()
    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'POST /api/combates/actual/hechizos'])
  })

  it('un_404_no_encontrado_en_una_accion_avisa_en_la_misma_pantalla_y_recarga', async () => {
    const usuario = await conCombateEnCurso()
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No hay un combate abierto'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate({ situacion: fabricaSituacion({ contexto: 'Situación recargada' }) })))

    await usuario.click(screen.getByRole('button', { name: NOMBRES[0] }))

    expect(await screen.findByRole('alert')).toHaveTextContent('No hay un combate abierto')
    expect(screen.queryByRole('button', { name: 'Reintentar' })).not.toBeInTheDocument()
    expect(screen.getByText('Situación recargada')).toBeInTheDocument()
    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'POST /api/combates/actual/hechizos', 'GET /api/partida'])
  })
})

describe('PantallaCombate: animaciones, calabozo y foco', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  async function conCombateEnCurso(parcial: Parameters<typeof partidaEnCombate>[0] = {}) {
    const usuario = userEvent.setup()
    montarApp(fetchMock, partidaEnCombate(parcial))
    await screen.findByRole('heading', { level: 1, name: 'Slime de SQL' })
    await waitFor(() => expect(screen.getByRole('button', { name: NOMBRES[0] })).toBeEnabled())
    return usuario
  }

  async function lanzar(usuario: ReturnType<typeof userEvent.setup>, ronda: VistaRonda) {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, ronda))
    await usuario.click(screen.getByRole('button', { name: NOMBRES[0] }))
  }

  const retrato = () => screen.getByRole('img', { name: 'Slime de SQL' }).parentElement!
  const corazonQueParpadea = () => [...document.querySelectorAll('.corazon')].findIndex((c) => c.classList.contains('corazon--perdido'))
  const error = (corazones: number) =>
    fabricaRonda({ efectividad: 'ERROR', danio: 0, codigoArreglado: null, partida: partidaEnCombate({ corazones }) })

  it('un_golpe_sacude_al_enemigo_y_la_sacudida_vuelve_con_el_resultado_siguiente', async () => {
    const usuario = await conCombateEnCurso()
    expect(retrato()).not.toHaveClass('retrato--golpeado')

    await lanzar(usuario, fabricaRonda({ danio: 2, partida: partidaEnCombate({ vidaEnemigo: 2 }) }))
    await screen.findByRole('heading', { name: '¡Golpe crítico!' })
    expect(retrato()).toHaveClass('retrato--golpeado')

    await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
    expect(retrato()).not.toHaveClass('retrato--golpeado')

    await lanzar(usuario, fabricaRonda({ efectividad: 'PARCIAL', danio: 1, partida: partidaEnCombate({ vidaEnemigo: 1 }) }))
    await screen.findByRole('heading', { name: 'Golpe parcial' })
    expect(retrato()).toHaveClass('retrato--golpeado')
  })

  it('un_error_hace_parpadear_el_corazon_recien_perdido_y_el_siguiente_error_el_suyo', async () => {
    const usuario = await conCombateEnCurso()

    await lanzar(usuario, error(4))
    await screen.findByRole('heading', { name: '¡Fallaste!' })
    expect(corazonQueParpadea()).toBe(4)
    expect(retrato()).not.toHaveClass('retrato--golpeado')

    await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
    expect(corazonQueParpadea()).toBe(-1)

    await lanzar(usuario, error(3))
    await screen.findByRole('heading', { name: '¡Fallaste!' })
    expect(corazonQueParpadea()).toBe(3)
  })

  it('un_combate_que_se_carga_con_corazones_perdidos_no_anima_nada', async () => {
    await conCombateEnCurso({ corazones: 3, vidaEnemigo: 2 })

    expect(corazonQueParpadea()).toBe(-1)
    expect(retrato()).not.toHaveClass('retrato--golpeado')
    expect(retrato()).not.toHaveClass('retrato--vencido')
  })

  it('volver_a_dibujar_el_mismo_resultado_no_reinicia_la_sacudida', () => {
    const partida = partidaEnCombate({ vidaEnemigo: 2 })
    const propiedades = {
      partida,
      combate: partida.combate!,
      ronda: fabricaRonda({ partida }),
      lanzado: null,
      enviando: false,
      error: null,
      onLanzar: () => {},
      onContinuar: () => {},
      onReintentar: () => {},
      onVolver: () => {},
    }
    const { rerender } = render(<PantallaCombate {...propiedades} />)
    const antes = retrato()

    rerender(<PantallaCombate {...propiedades} enviando={true} />)

    // El mismo nodo con la misma clase: la animación sigue su curso, no vuelve a empezar.
    expect(retrato()).toBe(antes)
    expect(antes).toHaveClass('retrato--golpeado')
  })

  it('el_enemigo_vencido_se_apaga_despues_del_ultimo_golpe', async () => {
    const usuario = await conCombateEnCurso()

    await lanzar(usuario, fabricaRonda({ partida: partidaEnCombate({ vidaEnemigo: 0, estado: 'GANADO', situacion: null }) }))
    await screen.findByRole('heading', { name: '¡Golpe crítico!' })

    expect(retrato()).toHaveClass('retrato--golpeado')
    expect(retrato()).toHaveClass('retrato--vencido')
    await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
    expect(retrato()).toHaveClass('retrato--vencido')
  })

  it('la_pantalla_de_combate_lleva_el_numero_de_su_calabozo', async () => {
    const partida = partidaEnCombate()
    montarApp(fetchMock, { ...partida, calabozo: { ...partida.calabozo, numero: 3 } })

    await screen.findByRole('heading', { level: 1, name: 'Slime de SQL' })

    expect(screen.getByRole('main')).toHaveAttribute('data-calabozo', '3')
  })

  it('el_foco_va_al_primer_hechizo_sin_bajar_la_pagina_y_se_ve_el_principio_de_la_pantalla', async () => {
    const enfocar = vi.spyOn(HTMLElement.prototype, 'focus')
    const desplazar = vi.spyOn(Element.prototype, 'scrollIntoView')

    await conCombateEnCurso()

    const primero = screen.getByRole('button', { name: NOMBRES[0] })
    expect(primero).toHaveFocus()
    expect(enfocar.mock.calls[enfocar.mock.contexts.indexOf(primero)]).toEqual([{ preventScroll: true }])
    expect(desplazar.mock.contexts.at(-1)).toBe(screen.getByRole('main'))
    expect(desplazar).toHaveBeenLastCalledWith({ block: 'start' })
  })

  it('al_aparecer_el_resultado_el_foco_va_a_su_titulo_sin_bajar_la_pagina', async () => {
    const usuario = await conCombateEnCurso()
    const enfocar = vi.spyOn(HTMLElement.prototype, 'focus')
    const desplazar = vi.spyOn(Element.prototype, 'scrollIntoView')

    await lanzar(usuario, fabricaRonda())

    // El foco llega con el efecto que corre después de dibujar el resultado.
    const titulo = await screen.findByRole('heading', { name: '¡Golpe crítico!' })
    await waitFor(() => expect(titulo).toHaveFocus())
    expect(enfocar.mock.calls[enfocar.mock.contexts.indexOf(titulo)]).toEqual([{ preventScroll: true }])
    expect(desplazar.mock.contexts.at(-1)).toBe(screen.getByRole('main'))
  })

  it('tras_un_lanzamiento_que_falla_la_pagina_no_vuelve_al_principio_y_el_foco_vuelve_al_hechizo_lanzado', async () => {
    const usuario = await conCombateEnCurso()
    let responder!: (respuesta: Response) => void
    fetchMock.mockReturnValueOnce(new Promise<Response>((r) => (responder = r)))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate()))
    const segundo = screen.getByRole('button', { name: NOMBRES[1] })
    await usuario.click(segundo)
    // El navegador saca el foco de un botón que se deshabilita; jsdom no lo hace (ni deja hacer
    // blur() sobre uno deshabilitado): el foco se lleva a un botón temporal que después se quita.
    const temporal = document.body.appendChild(document.createElement('button'))
    temporal.focus()
    temporal.remove()
    expect(segundo).not.toHaveFocus()
    const enfocar = vi.spyOn(HTMLElement.prototype, 'focus')
    const desplazar = vi.spyOn(Element.prototype, 'scrollIntoView')

    responder(respuestaError(409, 'conflicto', 'La partida cambió'))

    expect(await screen.findByRole('alert')).toHaveTextContent('La partida cambió')
    await waitFor(() => expect(segundo).toBeEnabled())
    expect(segundo).toHaveFocus()
    expect(enfocar.mock.calls[enfocar.mock.contexts.indexOf(segundo)]).toEqual([{ preventScroll: true }])
    expect(desplazar.mock.contexts).not.toContain(screen.getByRole('main'))
  })

  it('si_el_aviso_de_error_queda_fuera_de_la_vista_se_lo_trae_sin_ir_al_principio', async () => {
    const usuario = await conCombateEnCurso()
    const medir = Element.prototype.getBoundingClientRect
    vi.spyOn(Element.prototype, 'getBoundingClientRect').mockImplementation(function (this: Element) {
      // El jugador bajó hasta los hechizos: el aviso, que va arriba, queda por encima de la vista.
      return this.getAttribute('role') === 'alert' ? ({ top: -300, bottom: -276 } as DOMRect) : medir.call(this)
    })
    const desplazar = vi.spyOn(Element.prototype, 'scrollIntoView')
    fetchMock.mockResolvedValueOnce(respuestaError(409, 'conflicto', 'La partida cambió'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate()))

    await usuario.click(screen.getByRole('button', { name: NOMBRES[1] }))

    const aviso = await screen.findByRole('alert')
    await waitFor(() => expect(screen.getByRole('button', { name: NOMBRES[1] })).toBeEnabled())
    expect(desplazar.mock.contexts).toContain(aviso)
    expect(desplazar.mock.calls[desplazar.mock.contexts.indexOf(aviso)]).toEqual([{ block: 'nearest' }])
    expect(desplazar.mock.contexts).not.toContain(screen.getByRole('main'))
  })

  it('un_aviso_de_error_que_ya_se_ve_no_mueve_la_pagina', async () => {
    const usuario = await conCombateEnCurso()
    const desplazar = vi.spyOn(Element.prototype, 'scrollIntoView')
    fetchMock.mockResolvedValueOnce(respuestaError(409, 'conflicto', 'La partida cambió'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate()))

    await usuario.click(screen.getByRole('button', { name: NOMBRES[1] }))

    await screen.findByRole('alert')
    await waitFor(() => expect(screen.getByRole('button', { name: NOMBRES[1] })).toBeEnabled())
    expect(desplazar).not.toHaveBeenCalled()
  })

  it('antes_y_asi_queda_van_en_un_mismo_bloque_que_en_escritorio_los_pone_lado_a_lado', async () => {
    const usuario = await conCombateEnCurso()

    await lanzar(usuario, fabricaRonda())
    await screen.findByRole('heading', { name: 'Así queda' })
    expect(screen.getByRole('heading', { name: 'Antes' }).closest('.resultado__codigos')).toHaveClass('resultado__codigos--dos')

    await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
    await lanzar(usuario, error(4))
    await screen.findByRole('heading', { name: '¡Fallaste!' })
    expect(screen.getByRole('heading', { name: 'Antes' }).closest('.resultado__codigos')).not.toHaveClass('resultado__codigos--dos')
  })
})

describe('Codigo', () => {
  it('resalta_la_sintaxis_de_Java_y_parte_las_lineas_largas', () => {
    const { container } = render(<Codigo fuente={'@Override\npublic String nombre() { return "x"; }\n'} />)

    const pre = container.querySelector('pre')!
    expect(pre).toHaveStyle({ whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' })
    expect(pre.querySelector('code')).toBeInTheDocument()
    expect(screen.getByText('public')).toHaveStyle({ color: '#ff9ecb' })
    expect(screen.getByText('"x"')).toHaveStyle({ color: '#9be37f' })
    expect(screen.getByText('@Override')).toHaveStyle({ color: '#ffb36b' })
  })

  it('no_agrega_una_linea_vacia_por_el_salto_final', () => {
    const { container } = render(<Codigo fuente={'a();\nb();\n'} />)

    expect(container.querySelectorAll('code > div')).toHaveLength(2)
  })
})
