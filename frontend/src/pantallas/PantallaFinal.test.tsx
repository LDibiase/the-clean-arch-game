import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from '../App'
import { finales, mapaDelTesoro } from '../contenido/finales'
import { conSesion, respuestaError, respuestaJson, simularFetch } from '../test/ayudas'
import {
  fabricaCalabozoFinal,
  fabricaCombate,
  fabricaEstadisticas,
  fabricaRonda,
  fabricaSituacion,
  partidaContraElMonolito,
  partidaTerminada,
} from '../test/fabricas'
import { cuerpoDeLlamada, llamadas, montarApp } from '../test/montarApp'

const REPO = 'https://github.com/ejemplo/clean-arch-game'
const NOMBRES_DE_BOSSES = [
  'El Controller Obeso',
  'El Espectro Anémico',
  'El Service de Mil Cabezas',
  'El Dragón de la Base de Datos',
  'El Golem del Framework',
  'El Monolito',
]

describe('PantallaFinal', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    fetchMock = simularFetch()
    // "Tu recorrido" pide sus números al montarse; cada test que lo mira programa su propia respuesta.
    fetchMock.mockImplementation(async (url) =>
      String(url).endsWith('/api/partida/estadisticas') ? respuestaJson(200, fabricaEstadisticas()) : respuestaError(500, 'error_interno', 'Sin programar'),
    )
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  async function conFinal(partida = partidaTerminada()) {
    montarApp(fetchMock, partida)
    await screen.findByRole('heading', { level: 1, name: /Lo lograste/ })
    return userEvent.setup()
  }

  function filasDelMapa() {
    const seccion = screen.getByRole('region', { name: 'El tesoro: el repositorio' })
    return within(seccion).getAllByRole('heading', { level: 4 }).map((h) => h.closest('li')!)
  }

  it('final_muestra_el_texto_del_camino_elegido', async () => {
    await conFinal(partidaTerminada('ESTRANGULAR'))

    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('¡Lo lograste, Ana!')
    await waitFor(() => expect(screen.getByRole('heading', { level: 1 })).toHaveFocus())
    expect(screen.getByRole('heading', { level: 2, name: finales.ESTRANGULAR.titulo })).toBeInTheDocument()
    expect(screen.getByText(finales.ESTRANGULAR.texto)).toBeInTheDocument()
    expect(screen.queryByText(finales.REFACTOR_INTERNO.titulo)).not.toBeInTheDocument()
  })

  it.each(['ESTRANGULAR', 'REFACTOR_INTERNO'] as const)('el_final_de_%s_lista_tres_ganancias_y_tres_costos', async (camino) => {
    await conFinal(partidaTerminada(camino))

    const ganancias = within(screen.getByRole('heading', { level: 3, name: 'Se gana' }).parentElement!).getAllByRole('listitem')
    const costos = within(screen.getByRole('heading', { level: 3, name: 'Se paga' }).parentElement!).getAllByRole('listitem')
    expect(ganancias.map((li) => li.textContent)).toEqual(finales[camino].seGana)
    expect(costos.map((li) => li.textContent)).toEqual(finales[camino].sePaga)
    expect(ganancias).toHaveLength(3)
    expect(costos).toHaveLength(3)
  })

  it('el_final_muestra_al_heroe_frente_al_monolito_vencido', async () => {
    await conFinal()

    expect(document.querySelector('[data-sprite="heroe"]')).toBeInTheDocument()
    const monolito = document.querySelector('[data-sprite="c6-monolito"]')!
    expect(monolito).toHaveAttribute('aria-hidden', 'true')
    expect(monolito.parentElement).toHaveClass('retrato--vencido')
    expect(screen.getByRole('main')).toHaveAttribute('data-calabozo', '6')
  })

  it('el_mapa_tiene_seis_filas_con_los_nombres_exactos_de_los_jefes', async () => {
    await conFinal()

    const filas = filasDelMapa()
    expect(filas).toHaveLength(6)
    expect(filas.map((f) => within(f).getByRole('heading', { level: 4 }).textContent)).toEqual(NOMBRES_DE_BOSSES)
    for (const [i, fila] of filas.entries()) {
      expect(within(fila).getByText(mapaDelTesoro[i].concepto)).toBeInTheDocument()
      expect(within(fila).getByText(mapaDelTesoro[i].queMirar)).toBeInTheDocument()
    }
  })

  it('final_enlaza_al_repo_y_a_las_seis_rutas', async () => {
    await conFinal(partidaTerminada('ESTRANGULAR', { repoUrl: `${REPO}/` }))

    const principal = screen.getByRole('link', { name: /Abrir el repositorio/ })
    expect(principal).toHaveAttribute('href', REPO)
    const enlaces = screen.getAllByRole('link')
    const esperados = mapaDelTesoro.flatMap((f) => f.rutas)
    expect(enlaces).toHaveLength(esperados.length + 1)
    for (const ruta of esperados) {
      const tipo = ruta.endsWith('.md') ? 'blob' : 'tree'
      const href = `${REPO}/${tipo}/main/${ruta}`
      const enlace = enlaces.find((e) => e.getAttribute('href') === href)
      expect(enlace, href).toBeDefined()
      expect(enlace).toHaveTextContent(ruta)
    }
    expect(screen.getByRole('link', { name: /ejemplo-migracion\/README\.md/ })).toHaveAttribute(
      'href',
      `${REPO}/blob/main/ejemplo-migracion/README.md`,
    )
    expect(screen.getByRole('link', { name: /ejemplo-migracion\/antes/ })).toHaveAttribute(
      'href',
      `${REPO}/tree/main/ejemplo-migracion/antes`,
    )
  })

  it('los_enlaces_se_abren_en_una_pestana_nueva_y_lo_dicen', async () => {
    await conFinal()

    for (const enlace of screen.getAllByRole('link')) {
      expect(enlace).toHaveAttribute('target', '_blank')
      expect(enlace).toHaveAttribute('rel', 'noopener noreferrer')
      expect(enlace).toHaveAccessibleName(/se abre en una pestaña nueva/)
    }
  })

  it.each([null, '', '   '])('sin_repoUrl_(%j)_no_rompe_y_muestra_el_final_sin_enlaces', async (repoUrl) => {
    await conFinal(partidaTerminada('REFACTOR_INTERNO', { repoUrl }))

    expect(screen.queryAllByRole('link')).toHaveLength(0)
    expect(screen.getByRole('heading', { level: 2, name: finales.REFACTOR_INTERNO.titulo })).toBeInTheDocument()
    expect(filasDelMapa()).toHaveLength(6)
    expect(screen.getByText('backend/domain')).toBeInTheDocument()
    expect(screen.getByText('ejemplo-migracion/README.md')).toBeInTheDocument()
    expect(screen.getByText(/enlace al repositorio no está configurado/)).toBeInTheDocument()
  })

  it('con_repoUrl_no_aparece_el_aviso_de_que_no_esta_configurado', async () => {
    await conFinal()

    expect(screen.queryByText(/no está configurado/)).not.toBeInTheDocument()
  })

  it('los_encabezados_van_en_orden_con_un_solo_h1', async () => {
    await conFinal()

    const niveles = screen.getAllByRole('heading').map((h) => Number(h.tagName[1]))
    expect(niveles.filter((n) => n === 1)).toHaveLength(1)
    expect(niveles[0]).toBe(1)
    for (let i = 1; i < niveles.length; i++) {
      expect(niveles[i] - niveles[i - 1]).toBeLessThanOrEqual(1)
    }
  })

  it('rejugar_inicia_combate_con_el_boss_final', async () => {
    const usuario = await conFinal(partidaTerminada('ESTRANGULAR', { calabozo: fabricaCalabozoFinal({ id: 'jefe-del-estado' }) }))
    fetchMock.mockResolvedValueOnce(
      respuestaJson(200, partidaTerminada('ESTRANGULAR', { combate: fabricaCombate({ enemigoId: 'jefe-del-estado', ronda: 56 }) })),
    )

    await usuario.click(screen.getByRole('button', { name: 'Enfrentar a El Monolito por el otro camino' }))

    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'GET /api/partida/estadisticas', 'POST /api/combates'])
    expect(cuerpoDeLlamada(fetchMock, 2)).toEqual({ enemigoId: 'jefe-del-estado' })
    expect(await screen.findByRole('button', { name: /Mover la consulta/ })).toBeInTheDocument()
  })

  it('una_partida_terminada_al_recargar_va_directo_al_final_aunque_el_combate_ganado_siga_en_el_servidor', async () => {
    const ganado = fabricaCombate({ enemigoId: 'c6-monolito', estado: 'GANADO', situacion: null, vidaEnemigo: 0 })

    await conFinal(partidaTerminada('REFACTOR_INTERNO', { combate: ganado }))

    expect(screen.queryByRole('heading', { name: '¡Enemigo derrotado!' })).not.toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 2, name: finales.REFACTOR_INTERNO.titulo })).toBeInTheDocument()
  })

  it('ver_la_sala_y_ver_el_final_alternan_sin_volver_a_pedir_la_partida', async () => {
    const usuario = await conFinal()

    await usuario.click(screen.getByRole('button', { name: 'Ver la sala' }))

    expect(screen.getByRole('heading', { level: 1, name: 'La Cámara del Gran Registro' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Bajar al siguiente calabozo' })).not.toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Ver el final' }))
    expect(screen.getByRole('heading', { level: 1, name: /Lo lograste/ })).toBeInTheDocument()
    // Al volver al final, "Tu recorrido" se monta de nuevo y vuelve a pedir sus números; la partida no.
    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'GET /api/partida/estadisticas', 'GET /api/partida/estadisticas'])
  })

  it('desde_la_sala_de_una_partida_no_terminada_no_hay_ver_el_final', async () => {
    montarApp(fetchMock, partidaContraElMonolito(null))

    expect(await screen.findByRole('heading', { level: 1, name: 'La Cámara del Gran Registro' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Ver el final' })).not.toBeInTheDocument()
  })

  it('un_404_no_encontrado_al_rejugar_avisa_en_el_final_y_recarga', async () => {
    const usuario = await conFinal()
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No existe ese enemigo'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaTerminada()))

    await usuario.click(screen.getByRole('button', { name: /Enfrentar a El Monolito/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('La partida cambió; te la mostramos como está ahora.')
    expect(screen.getByRole('heading', { level: 1, name: /Lo lograste/ })).toBeInTheDocument()
    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'GET /api/partida/estadisticas', 'POST /api/combates', 'GET /api/partida'])
  })

  it('un_repoUrl_que_no_es_http_no_genera_enlaces', async () => {
    await conFinal(partidaTerminada('ESTRANGULAR', { repoUrl: 'javascript:alert(1)' }))

    expect(screen.queryAllByRole('link')).toHaveLength(0)
    expect(screen.getByText(/no está configurado/)).toBeInTheDocument()
  })

  it('un_repoUrl_con_sufijo_git_se_usa_sin_el', async () => {
    await conFinal(partidaTerminada('ESTRANGULAR', { repoUrl: `${REPO}.git` }))

    expect(screen.getByRole('link', { name: /Abrir el repositorio/ })).toHaveAttribute('href', REPO)
    expect(screen.getAllByRole('link')[1]).toHaveAttribute('href', `${REPO}/tree/main/ejemplo-migracion/antes`)
  })

  it('perder_la_revancha_de_una_partida_terminada_ofrece_Reintentar_y_Ver_el_final', async () => {
    const perdido = fabricaCombate({ enemigoId: 'c6-monolito', estado: 'PERDIDO', situacion: null, corazones: 0 })
    montarApp(fetchMock, partidaTerminada('ESTRANGULAR', { combate: perdido }))
    const usuario = userEvent.setup()

    expect(await screen.findByRole('button', { name: 'Reintentar' })).toBeInTheDocument()
    await usuario.click(screen.getByRole('button', { name: 'Ver el final' }))

    expect(screen.getByRole('heading', { level: 1, name: /Lo lograste/ })).toBeInTheDocument()
  })

  it('perder_en_una_partida_no_terminada_ofrece_solo_Reintentar', async () => {
    montarApp(fetchMock, partidaContraElMonolito(fabricaCombate({ enemigoId: 'c6-monolito', estado: 'PERDIDO', situacion: null })))

    expect(await screen.findByRole('button', { name: 'Reintentar' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Ver el final' })).not.toBeInTheDocument()
  })

  it('un_reintento_exitoso_tras_una_carga_fallida_va_directo_al_final', async () => {
    conSesion()
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))
    const ganado = fabricaCombate({ enemigoId: 'c6-monolito', estado: 'GANADO', situacion: null, vidaEnemigo: 0 })
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaTerminada('REFACTOR_INTERNO', { combate: ganado })))
    const usuario = userEvent.setup()
    render(<App />)

    await usuario.click(await screen.findByRole('button', { name: 'Reintentar' }))

    expect(await screen.findByRole('heading', { level: 2, name: finales.REFACTOR_INTERNO.titulo })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: '¡Enemigo derrotado!' })).not.toBeInTheDocument()
  })

  it('si_la_partida_ya_no_existe_tras_un_404_en_una_accion_se_vuelve_al_titulo', async () => {
    const usuario = await conFinal()
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No existe el jugador'))
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No existe el jugador'))

    await usuario.click(screen.getByRole('button', { name: /Enfrentar a El Monolito/ }))

    expect(await screen.findByLabelText('Tu apodo')).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  describe('tu_recorrido', () => {
    it('aparece_antes_del_tesoro_y_con_los_datos_del_jugador', async () => {
      montarApp(fetchMock, partidaTerminada())
      fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaEstadisticas()))
      await screen.findByRole('heading', { level: 1, name: /Lo lograste/ })

      const recorrido = await screen.findByRole('region', { name: 'Tu recorrido' })

      const tesoro = screen.getByRole('region', { name: 'El tesoro: el repositorio' })
      expect(recorrido.compareDocumentPosition(tesoro) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
      expect(await within(recorrido).findByRole('table', { name: 'Por calabozo' })).toBeInTheDocument()
      expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'GET /api/partida/estadisticas'])
    })

    it('si_no_carga_el_resto_de_la_pantalla_funciona_igual', async () => {
      montarApp(fetchMock, partidaTerminada())
      fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))
      const usuario = userEvent.setup()

      expect(await screen.findByText('No pudimos cargar tu recorrido.')).toBeInTheDocument()
      expect(screen.getByRole('region', { name: 'El tesoro: el repositorio' })).toBeInTheDocument()
      await usuario.click(screen.getByRole('button', { name: 'Ver la sala' }))

      expect(screen.getByRole('heading', { level: 1, name: 'La Cámara del Gran Registro' })).toBeInTheDocument()
    })

    it('un_401_sin_sesion_vuelve_al_titulo_con_el_aviso', async () => {
      montarApp(fetchMock, partidaTerminada())
      fetchMock.mockResolvedValueOnce(respuestaError(401, 'sin_sesion', 'Tu sesión terminó'))

      expect(await screen.findByLabelText('Tu apodo')).toBeInTheDocument()
      expect(screen.getByText('Tu sesión terminó. Volvé a entrar.')).toBeInTheDocument()
      expect(screen.queryByRole('heading', { level: 1, name: /Lo lograste/ })).not.toBeInTheDocument()
    })
  })

  describe('el_recorrido_completo_contra_el_jefe_final', () => {
    const ganadoPorCamino = (camino: 'ESTRANGULAR' | 'REFACTOR_INTERNO') =>
      partidaTerminada(camino, {
        combate: fabricaCombate({ enemigoId: 'c6-monolito', estado: 'GANADO', situacion: null, vidaEnemigo: 0 }),
      })

    async function ganarElJefe(usuario: ReturnType<typeof userEvent.setup>, camino: 'ESTRANGULAR' | 'REFACTOR_INTERNO') {
      fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaRonda({ partida: ganadoPorCamino(camino) })))
      await usuario.click(await screen.findByRole('button', { name: /Mover la consulta/ }))
      await usuario.click(await screen.findByRole('button', { name: 'Continuar' }))
    }

    it('tras_ganar_se_ve_primero_la_victoria_y_al_cerrarla_el_final', async () => {
      montarApp(
        fetchMock,
        partidaContraElMonolito(fabricaCombate({ enemigoId: 'c6-monolito', situacion: fabricaSituacion() }), {
          caminoElegido: 'ESTRANGULAR',
        }),
      )
      const usuario = userEvent.setup()

      await ganarElJefe(usuario, 'ESTRANGULAR')

      expect(screen.getByRole('heading', { name: '¡Enemigo derrotado!' })).toBeInTheDocument()
      await usuario.click(screen.getByRole('button', { name: 'Ver el final' }))
      expect(screen.getByRole('heading', { level: 2, name: finales.ESTRANGULAR.titulo })).toBeInTheDocument()
    })

    it('una_revancha_empezada_desde_la_sala_termina_en_el_final_y_no_en_la_sala', async () => {
      montarApp(fetchMock, partidaTerminada('ESTRANGULAR'))
      const usuario = userEvent.setup()
      await usuario.click(await screen.findByRole('button', { name: 'Ver la sala' }))
      fetchMock.mockResolvedValueOnce(
        respuestaJson(200, partidaTerminada('ESTRANGULAR', { combate: fabricaCombate({ enemigoId: 'c6-monolito' }) })),
      )
      await usuario.click(screen.getByRole('button', { name: 'Enfrentar' }))

      await ganarElJefe(usuario, 'REFACTOR_INTERNO')
      await usuario.click(screen.getByRole('button', { name: 'Ver el final' }))

      expect(screen.getByRole('heading', { level: 2, name: finales.REFACTOR_INTERNO.titulo })).toBeInTheDocument()
    })

    it('tras_la_revancha_la_segunda_victoria_tambien_muestra_su_pantalla_de_cierre', async () => {
      montarApp(fetchMock, partidaContraElMonolito(fabricaCombate({ enemigoId: 'c6-monolito' })))
      const usuario = userEvent.setup()
      await ganarElJefe(usuario, 'ESTRANGULAR')
      await usuario.click(screen.getByRole('button', { name: 'Ver el final' }))
      fetchMock.mockResolvedValueOnce(
        respuestaJson(200, partidaTerminada('ESTRANGULAR', { combate: fabricaCombate({ enemigoId: 'c6-monolito' }) })),
      )
      await usuario.click(screen.getByRole('button', { name: 'Enfrentar a El Monolito por el otro camino' }))

      await ganarElJefe(usuario, 'REFACTOR_INTERNO')

      expect(screen.getByRole('heading', { name: '¡Enemigo derrotado!' })).toBeInTheDocument()
      await usuario.click(screen.getByRole('button', { name: 'Ver el final' }))
      expect(screen.getByRole('heading', { level: 2, name: finales.REFACTOR_INTERNO.titulo })).toBeInTheDocument()
    })
  })
})
