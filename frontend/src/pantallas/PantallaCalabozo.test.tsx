import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { respuestaError, respuestaJson, simularFetch, sinSesion } from '../test/ayudas'
import App from '../App'
import { PantallaCalabozo } from './PantallaCalabozo'
import {
  enemigosDelCalabozo1,
  fabricaCalabozo,
  fabricaCombate,
  fabricaEnemigo,
  fabricaPartida,
  partidaContraElMonolito,
  partidaEnCombate,
  partidaTerminada,
} from '../test/fabricas'
import { cuerpoDeLlamada, llamadas, montarApp } from '../test/montarApp'
import { Sprite } from '../sprites/Sprite'
import { sprites } from '../sprites/definiciones'

describe('PantallaCalabozo', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  function elemento(nombre: string): HTMLElement {
    return screen.getByRole('heading', { name: nombre }).closest('li')!
  }

  it('muestra_el_numero_del_calabozo_su_nombre_y_su_introduccion', async () => {
    montarApp(fetchMock, fabricaPartida({ calabozo: fabricaCalabozo({ numero: 2, total: 6, introduccion: 'Una introducción larga.' }) }))

    expect(await screen.findByRole('heading', { level: 1, name: 'La Cripta del Controller' })).toBeInTheDocument()
    expect(screen.getByText(/Calabozo 2 de 6/)).toBeInTheDocument()
    expect(screen.getByText('Una introducción larga.')).toBeInTheDocument()
    expect(screen.getAllByRole('heading', { level: 1 })).toHaveLength(1)
  })

  it('lista_los_enemigos_en_orden_con_su_concepto', async () => {
    montarApp(fetchMock, fabricaPartida())

    await screen.findByRole('heading', { level: 1 })

    const items = screen.getAllByRole('listitem')
    expect(items.map((i) => within(i).getByRole('heading').textContent)).toEqual([
      'Slime de SQL',
      'Duende de Validaciones',
      'Controller Obeso',
    ])
    expect(within(items[0]).getByText('El acceso a datos no va en el controller')).toBeInTheDocument()
  })

  it('solo_el_enemigo_disponible_es_clickeable', async () => {
    const enemigos = [
      fabricaEnemigo({ vencido: true }),
      fabricaEnemigo({ id: 'c1-duende-validaciones', nombre: 'Duende de Validaciones', disponible: true }),
      fabricaEnemigo({ id: 'c1-controller-obeso', nombre: 'Controller Obeso', tipo: 'BOSS' }),
    ]
    const usuario = userEvent.setup()
    montarApp(fetchMock, fabricaPartida({ calabozo: fabricaCalabozo({ enemigos }) }))
    await screen.findByRole('heading', { level: 1 })

    // "Cerrar sesión" no es de un enemigo: solo cuentan los botones de combate.
    const botones = screen.getAllByRole('button', { name: /Enfrentar|Bajar/ })
    expect(botones).toHaveLength(1)
    expect(within(elemento('Duende de Validaciones')).getByRole('button', { name: 'Enfrentar' })).toBeEnabled()
    expect(within(elemento('Slime de SQL')).queryByRole('button')).not.toBeInTheDocument()
    expect(within(elemento('Controller Obeso')).queryByRole('button')).not.toBeInTheDocument()

    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate({ enemigoId: 'c1-duende-validaciones', ronda: 2 })))
    await usuario.click(botones[0])

    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'POST /api/combates'])
    expect(cuerpoDeLlamada(fetchMock, 1)).toEqual({ enemigoId: 'c1-duende-validaciones' })
  })

  it('los_enemigos_vencidos_y_bloqueados_tienen_una_etiqueta_de_texto', async () => {
    const enemigos = enemigosDelCalabozo1()
    enemigos[0] = { ...enemigos[0], vencido: true, disponible: false }
    enemigos[1] = { ...enemigos[1], disponible: true }
    montarApp(fetchMock, fabricaPartida({ calabozo: fabricaCalabozo({ enemigos }) }))
    await screen.findByRole('heading', { level: 1 })

    expect(within(elemento('Slime de SQL')).getByText('Vencido')).toBeInTheDocument()
    expect(elemento('Slime de SQL')).toHaveClass('enemigo--vencido')
    expect(within(elemento('Controller Obeso')).getByText('Bloqueado')).toBeInTheDocument()
    expect(within(elemento('Duende de Validaciones')).queryByText('Bloqueado')).not.toBeInTheDocument()
    expect(within(elemento('Duende de Validaciones')).queryByText('Vencido')).not.toBeInTheDocument()
  })

  it('el_jefe_se_distingue_con_la_etiqueta_Jefe', async () => {
    montarApp(fetchMock, fabricaPartida())
    await screen.findByRole('heading', { level: 1 })

    expect(within(elemento('Controller Obeso')).getByText('Jefe')).toBeInTheDocument()
    expect(within(elemento('Slime de SQL')).queryByText('Jefe')).not.toBeInTheDocument()
    expect(screen.getAllByText('Jefe')).toHaveLength(1)
  })

  it('bajar_solo_aparece_si_puedeBajar', async () => {
    const usuario = userEvent.setup()
    const { unmount } = montarApp(fetchMock, fabricaPartida({ puedeBajar: false }))
    await screen.findByRole('heading', { level: 1 })
    expect(screen.queryByRole('button', { name: 'Bajar al siguiente calabozo' })).not.toBeInTheDocument()
    unmount()

    montarApp(fetchMock, fabricaPartida({ puedeBajar: true }))
    const boton = await screen.findByRole('button', { name: 'Bajar al siguiente calabozo' })
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaPartida({ calabozo: fabricaCalabozo({ numero: 2 }) })))
    await usuario.click(boton)

    expect(await screen.findByText(/Calabozo 2 de 6/)).toBeInTheDocument()
    expect(llamadas(fetchMock).at(-1)).toBe('POST /api/partida/bajar')
  })

  it('los_botones_se_deshabilitan_mientras_se_envia', async () => {
    const usuario = userEvent.setup()
    montarApp(fetchMock, fabricaPartida({ puedeBajar: true }))
    const enfrentar = await screen.findByRole('button', { name: 'Enfrentar' })
    fetchMock.mockReturnValueOnce(new Promise<Response>(() => {}))

    await usuario.click(enfrentar)

    expect(screen.getByRole('button', { name: 'Enfrentar' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Bajar al siguiente calabozo' })).toBeDisabled()
    await usuario.click(screen.getByRole('button', { name: 'Enfrentar' }))
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('error_409_muestra_el_mensaje_y_recarga_la_partida', async () => {
    const usuario = userEvent.setup()
    montarApp(fetchMock, fabricaPartida())
    const enfrentar = await screen.findByRole('button', { name: 'Enfrentar' })
    fetchMock.mockResolvedValueOnce(respuestaError(409, 'regla_violada', 'Ese enemigo todavía no está disponible'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaPartida({ puedeBajar: true })))

    await usuario.click(enfrentar)

    expect(await screen.findByRole('alert')).toHaveTextContent('La partida cambió; te la mostramos como está ahora.')
    expect(screen.queryByText(/Ese enemigo todavía no está disponible/)).not.toBeInTheDocument()
    expect(llamadas(fetchMock)).toEqual(['GET /api/partida', 'POST /api/combates', 'GET /api/partida'])
    expect(screen.getByRole('button', { name: 'Bajar al siguiente calabozo' })).toBeInTheDocument()
  })

  it('el_error_desaparece_con_la_siguiente_accion_exitosa', async () => {
    const usuario = userEvent.setup()
    montarApp(fetchMock, fabricaPartida())
    fetchMock.mockResolvedValueOnce(respuestaError(409, 'conflicto', 'La partida cambió'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaPartida()))
    await usuario.click(await screen.findByRole('button', { name: 'Enfrentar' }))
    expect(await screen.findByRole('alert')).toBeInTheDocument()

    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate()))
    await usuario.click(screen.getByRole('button', { name: 'Enfrentar' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Slime de SQL' })).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('la_sala_lleva_el_numero_de_su_calabozo', async () => {
    montarApp(fetchMock, fabricaPartida({ calabozo: fabricaCalabozo({ numero: 4 }) }))

    await screen.findByRole('heading', { level: 1 })

    expect(screen.getByRole('main')).toHaveAttribute('data-calabozo', '4')
  })

  it('al_bajar_al_calabozo_siguiente_se_ve_el_principio_de_la_pantalla', async () => {
    const usuario = userEvent.setup()
    montarApp(fetchMock, fabricaPartida({ puedeBajar: true }))
    await screen.findByRole('heading', { level: 1, name: 'La Cripta del Controller' })
    const desplazar = vi.spyOn(Element.prototype, 'scrollIntoView')
    const siguiente = fabricaPartida({ calabozo: fabricaCalabozo({ numero: 2, nombre: 'El Osario de los Setters' }) })
    fetchMock.mockResolvedValueOnce(respuestaJson(200, siguiente))

    await usuario.click(screen.getByRole('button', { name: 'Bajar al siguiente calabozo' }))

    await screen.findByRole('heading', { level: 1, name: 'El Osario de los Setters' })
    expect(desplazar).toHaveBeenCalledWith({ block: 'start' })
    expect(desplazar.mock.contexts).toContain(screen.getByRole('main'))
  })

  it('la_sala_muestra_el_diagrama_de_capas_de_su_calabozo_junto_a_la_introduccion_y_antes_de_los_enemigos', async () => {
    montarApp(fetchMock, fabricaPartida({ calabozo: fabricaCalabozo({ numero: 3, introduccion: 'Una introducción larga.' }) }))
    await screen.findByRole('heading', { level: 1 })

    const diagrama = screen.getByRole('img', { name: 'Diagrama de capas' })
    expect(diagrama.querySelector('[data-zona]')).toHaveAttribute('data-zona', 'casos-de-uso')
    const introduccion = screen.getByText('Una introducción larga.')
    const figura = diagrama.closest('figure')!
    // Van juntos (en escritorio, lado a lado) y antes de la lista de enemigos.
    expect(introduccion.parentElement).toHaveClass('sala__presentacion')
    expect(figura.parentElement).toBe(introduccion.parentElement)
    expect(introduccion.compareDocumentPosition(figura) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    expect(figura.compareDocumentPosition(screen.getAllByRole('listitem')[0]) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
  })

  it('el_diagrama_de_capas_sigue_al_calabozo_al_bajar', async () => {
    const usuario = userEvent.setup()
    montarApp(fetchMock, fabricaPartida({ puedeBajar: true }))
    await screen.findByRole('heading', { level: 1 })
    expect(document.querySelector('[data-zona]')).toHaveAttribute('data-zona', 'adapters')
    fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaPartida({ calabozo: fabricaCalabozo({ numero: 2 }) })))

    await usuario.click(screen.getByRole('button', { name: 'Bajar al siguiente calabozo' }))

    await screen.findByText(/Calabozo 2 de 6/)
    expect(document.querySelector('[data-zona]')).toHaveAttribute('data-zona', 'dominio')
  })

  it('un_enemigo_sin_sprite_se_dibuja_igual', async () => {
    const enemigos = [fabricaEnemigo({ id: 'c9-sin-dibujo', nombre: 'Sin Dibujo', disponible: true })]
    montarApp(fetchMock, fabricaPartida({ calabozo: fabricaCalabozo({ enemigos }) }))

    await screen.findByRole('heading', { name: 'Sin Dibujo' })

    expect(elemento('Sin Dibujo').querySelector('svg')).toHaveAttribute('data-sprite', 'desconocido')
  })
})

describe('el diagrama de capas', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  function hayDiagrama(): boolean {
    return document.querySelector('.capas') !== null || screen.queryByRole('img', { name: 'Diagrama de capas' }) !== null
  }

  it('esta_en_la_sala', async () => {
    montarApp(fetchMock, fabricaPartida())
    await screen.findByRole('heading', { level: 1, name: 'La Cripta del Controller' })

    expect(hayDiagrama()).toBe(true)
  })

  /** El boss del calabozo 1 recién vencido: la victoria del calabozo. */
  function bossVencido() {
    return fabricaPartida({
      calabozo: fabricaCalabozo({ enemigos: enemigosDelCalabozo1().map((e) => ({ ...e, vencido: true, disponible: false })) }),
      combate: fabricaCombate({ enemigoId: 'c1-controller-obeso', vidaEnemigo: 0, vidaMaxima: 10, estado: 'GANADO', situacion: null }),
      puedeBajar: true,
    })
  }

  it.each([
    ['el_combate', () => partidaEnCombate(), 'Slime de SQL'],
    ['la_victoria_sobre_un_enemigo', () => partidaEnCombate({ estado: 'GANADO', vidaEnemigo: 0, situacion: null }), '¡Enemigo derrotado!'],
    ['la_victoria_del_calabozo', bossVencido, '¡Calabozo superado!'],
    ['la_eleccion_de_camino', () => partidaContraElMonolito(), /El Monolito/],
    ['el_final', () => partidaTerminada(), /Lo lograste/],
  ])('no_esta_en_%s', async (_, partida, titulo) => {
    montarApp(fetchMock, partida())
    await screen.findByRole('heading', { name: titulo })

    expect(hayDiagrama()).toBe(false)
  })

  it('ofrece_cerrar_sesion_como_boton_de_texto', async () => {
    const alCerrar = vi.fn()
    const usuario = userEvent.setup()
    render(<PantallaCalabozo partida={fabricaPartida()} enviando={false} error={null} onEnfrentar={() => {}} onBajar={() => {}} onCerrarSesion={alCerrar} />)

    const boton = screen.getByRole('button', { name: 'Cerrar sesión' })
    await usuario.click(boton)

    expect(boton).toHaveClass('boton--texto')
    expect(alCerrar).toHaveBeenCalledTimes(1)
  })

  it('cerrar_sesion_esta_deshabilitado_mientras_se_envia', () => {
    render(<PantallaCalabozo partida={fabricaPartida()} enviando={true} error={null} onEnfrentar={() => {}} onBajar={() => {}} onCerrarSesion={() => {}} />)

    expect(screen.getByRole('button', { name: 'Cerrar sesión' })).toBeDisabled()
  })

  it('no_esta_en_el_titulo', async () => {
    sinSesion()
    render(<App />)
    await screen.findByRole('heading', { level: 1, name: 'The Clean Arch Game' })

    expect(hayDiagrama()).toBe(false)
  })
})

describe('Sprite', () => {
  /** Las celdas "x,y=color" que tienen color en la definición. */
  function pixelesNoTransparentes(id: string): string[] {
    const { paleta, filas } = sprites[id]
    return filas.flatMap((fila, y) => [...fila].flatMap((c, x) => (c === '.' ? [] : [`${x},${y}=${paleta[c]}`]))).sort()
  }

  /** Las celdas que cubren los rect dibujados (cada rect es una tira de una fila de alto). */
  function pixelesDibujados(svg: Element): string[] {
    return [...svg.querySelectorAll('rect')]
      .flatMap((rect) => {
        const [x, y, largo] = ['x', 'y', 'width'].map((a) => Number(rect.getAttribute(a)))
        expect(rect).toHaveAttribute('height', '1')
        return Array.from({ length: largo }, (_, i) => `${x + i},${y}=${rect.getAttribute('fill')}`)
      })
      .sort()
  }

  it('dibuja_exactamente_los_pixeles_no_transparentes_con_bordes_nitidos_y_escala', () => {
    const { container } = render(<Sprite id="c1-slime-sql" escala={5} />)
    const { filas } = sprites['c1-slime-sql']
    const [ancho, alto] = [filas[0].length, filas.length]

    const svg = container.querySelector('svg')!
    expect(svg).toHaveAttribute('shape-rendering', 'crispEdges')
    expect(pixelesDibujados(svg)).toEqual(pixelesNoTransparentes('c1-slime-sql'))
    expect(svg).toHaveAttribute('width', String(ancho * 5))
    expect(svg).toHaveAttribute('height', String(alto * 5))
    expect(svg).toHaveAttribute('viewBox', `0 0 ${ancho} ${alto}`)
    // El CSS de un retrato calcula el tamaño con la grilla: ancho x alto por una escala entera.
    expect(svg.style.getPropertyValue('--ancho')).toBe(String(ancho))
    expect(svg.style.getPropertyValue('--alto')).toBe(String(alto))
  })

  it('sprite_desconocido_no_rompe', () => {
    const { container } = render(<Sprite id="no-existe" />)

    expect(container.querySelector('svg')).toHaveAttribute('data-sprite', 'desconocido')
    expect(pixelesDibujados(container.querySelector('svg')!)).toEqual(pixelesNoTransparentes('desconocido'))
  })

  it('una_tira_de_pixeles_seguidos_del_mismo_color_es_un_solo_rect', () => {
    const { container } = render(<Sprite id="desconocido" />)
    const { paleta, filas } = sprites.desconocido

    // La fila 1 es el borde de arriba del cartel: contorno, 14 píxeles de marco y contorno.
    expect(filas[1]).toBe('kxxxxxxxxxxxxxxk')
    const marco = container.querySelector('rect[x="1"][y="1"]')!
    expect(marco).toHaveAttribute('width', '14')
    expect(marco).toHaveAttribute('fill', paleta.x)
    expect(container.querySelectorAll('rect[y="1"]')).toHaveLength(3)
  })

  it('un_id_heredado_de_Object_tambien_cae_en_desconocido', () => {
    const { container } = render(<Sprite id="constructor" />)

    expect(container.querySelector('svg')).toHaveAttribute('data-sprite', 'desconocido')
  })

  it('con_etiqueta_es_una_imagen_y_sin_ella_es_decorativo', () => {
    const { rerender } = render(<Sprite id="heroe" etiqueta="Tu personaje" />)
    expect(screen.getByRole('img', { name: 'Tu personaje' })).toBeInTheDocument()

    rerender(<Sprite id="heroe" />)
    expect(screen.queryByRole('img')).not.toBeInTheDocument()
    expect(document.querySelector('svg')).toHaveAttribute('aria-hidden', 'true')
  })
})
