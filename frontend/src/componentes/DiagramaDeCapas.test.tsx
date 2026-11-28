import { render, screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { CAPAS, problemas, REGLA_DE_DEPENDENCIA } from '../contenido/capas'
import { DiagramaDeCapas } from './DiagramaDeCapas'

const ZONAS = ['adapters', 'dominio', 'casos-de-uso', 'flecha', 'frameworks', 'todo']
const MARCAS = ['rayas', 'rayas', 'rayas', 'flecha-al-reves', 'rayas', 'mezcla']

function dibujar(calabozo: number) {
  const { container } = render(<DiagramaDeCapas calabozo={calabozo} />)
  return { container, imagen: screen.getByRole('img', { name: /Diagrama de capas/ }) }
}

/** El lado de una celda en unidades del viewBox: todos los rect del dibujo miden una celda de alto. */
function tamanioDeCelda(imagen: Element): number {
  return Number(imagen.querySelector('rect')!.getAttribute('height'))
}

/** La tinta de cada celda "x,y" del dibujo, a partir de sus rect. */
function celdasDe(imagen: Element): Map<string, string> {
  const celda = tamanioDeCelda(imagen)
  const tintas = new Map<string, string>()
  for (const grupo of imagen.querySelectorAll('[data-tinta]')) {
    for (const rect of grupo.querySelectorAll('rect')) {
      const [x, y, ancho] = ['x', 'y', 'width'].map((a) => Number(rect.getAttribute(a)) / celda)
      for (let i = 0; i < ancho; i++) tintas.set(`${x + i},${y}`, grupo.getAttribute('data-tinta')!)
    }
  }
  return tintas
}

/** Los rect de una tinta dentro de `raiz`. */
function rectsDe(raiz: Element, tinta: string): Element[] {
  return [...raiz.querySelectorAll(`[data-tinta="${tinta}"] rect`)]
}

describe('DiagramaDeCapas', () => {
  it.each([1, 2, 3, 4, 5, 6])('el_calabozo_%i_resalta_su_zona_y_dice_que_anda_mal_ahi', (numero) => {
    const { container } = dibujar(numero)

    const resaltadas = container.querySelectorAll('[data-zona]')
    expect(resaltadas).toHaveLength(1)
    expect(resaltadas[0]).toHaveAttribute('data-zona', ZONAS[numero - 1])
    expect(screen.getByRole('heading', { name: 'En este calabozo' })).toBeVisible()
    expect(screen.getByText(problemas[numero].texto)).toBeVisible()
  })

  /** La descripción accesible del dibujo. */
  function descripcionDe(imagen: HTMLElement): string {
    const descripcion = document.getElementById(imagen.getAttribute('aria-describedby')!)!.textContent!
    expect(imagen).toHaveAccessibleDescription(descripcion)
    return descripcion
  }

  it.each([1, 2, 3, 4, 5, 6])('el_texto_alternativo_del_calabozo_%i_dice_lo_mismo_que_el_dibujo', (numero) => {
    const { imagen } = dibujar(numero)

    expect(imagen).toHaveAccessibleName('Diagrama de capas')
    const descripcion = descripcionDe(imagen)
    const posiciones = CAPAS.map((c) => descripcion.indexOf(`${c.nombre} (${c.detalle})`))
    expect(posiciones.every((p) => p >= 0)).toBe(true)
    expect([...posiciones].sort((a, b) => a - b)).toEqual(posiciones)
    expect(descripcion).toContain(REGLA_DE_DEPENDENCIA.toLowerCase())
    expect(descripcion).toContain(problemas[numero].resaltado)
  })

  it.each([1, 2, 3, 4, 5, 6])('el_texto_del_calabozo_%i_se_lee_una_sola_vez_en_el_texto_visible_y_no_en_la_descripcion', (numero) => {
    const { imagen } = dibujar(numero)

    expect(descripcionDe(imagen)).not.toContain(problemas[numero].texto)
    expect(screen.getAllByText(problemas[numero].texto)).toHaveLength(1)
  })

  it.each([1, 2, 3, 5, 6])('en_el_calabozo_%i_la_descripcion_dice_que_las_flechas_van_hacia_el_centro', (numero) => {
    const descripcion = descripcionDe(dibujar(numero).imagen)

    expect(descripcion).toContain('Las flechas cruzan los anillos hacia el centro')
    expect(descripcion).not.toMatch(/apunta hacia afuera/)
  })

  it('en_el_calabozo_4_la_descripcion_dice_que_una_flecha_apunta_hacia_afuera_y_la_otra_al_centro', () => {
    const descripcion = descripcionDe(dibujar(4).imagen)

    expect(descripcion).not.toContain('Las flechas cruzan los anillos hacia el centro')
    expect(descripcion).toMatch(/una apunta hacia afuera, desde casos de uso hacia adapters, y la otra hacia el centro/)
  })

  it('en_el_calabozo_4_la_contraflecha_apunta_hacia_afuera_con_la_punta_en_adapters', () => {
    const { imagen } = dibujar(4)
    const tintas = celdasDe(imagen)
    const contraflecha = [...tintas].filter(([, tinta]) => tinta === 'contraflecha').map(([clave]) => clave.split(',').map(Number))
    const lado = Number(imagen.getAttribute('viewBox')!.split(' ')[2]) / tamanioDeCelda(imagen)
    const centro = (lado - 1) / 2
    const distancia = ([x, y]: number[]) => Math.hypot(x - centro, y - centro)

    // La punta es una sola celda en la columna (o fila) más angosta de la cabeza; la base, la más ancha.
    const columnas = new Map<number, number[][]>()
    for (const celda of contraflecha) columnas.set(celda[0], [...(columnas.get(celda[0]) ?? []), celda])
    const base = [...columnas.values()].reduce((a, b) => (b.length > a.length ? b : a))
    let x = base[0][0]
    const sentido = (columnas.get(x + 1)?.length ?? 0) === base.length - 2 ? 1 : -1
    while ((columnas.get(x + sentido)?.length ?? 0) === columnas.get(x)!.length - 2) x += sentido
    const punta = columnas.get(x)!
    expect(punta).toHaveLength(1)
    expect(base.length).toBeGreaterThan(1)

    expect(distancia(punta[0])).toBeGreaterThan(Math.max(...base.map(distancia)))
    // Pasando el contorno de la flecha, alrededor de la punta está el anillo de adapters.
    const [px, py] = punta[0]
    expect(tintas.get(`${px},${py - 2}`)).toBe('adapters')
    expect(tintas.get(`${px},${py + 2}`)).toBe('adapters')
  })

  it.each([1, 2, 3, 4, 5, 6])('lo_resaltado_del_calabozo_%i_se_distingue_sin_depender_del_color', (numero) => {
    const { container } = dibujar(numero)
    const zona = container.querySelector('[data-zona]')!

    expect(zona).toHaveAttribute('data-marca', MARCAS[numero - 1])
    if (MARCAS[numero - 1] === 'rayas') {
      // Rayas en diagonal: celdas de acento y celdas de raya alternadas.
      expect(rectsDe(zona, 'acento').length).toBeGreaterThan(0)
      expect(rectsDe(zona, 'raya').length).toBeGreaterThan(0)
    }
    if (MARCAS[numero - 1] === 'flecha-al-reves') {
      // La flecha al revés, con su contorno, y la frontera que cruza punteada.
      expect(rectsDe(zona, 'contraflecha').length).toBeGreaterThan(0)
      expect(rectsDe(zona, 'linea').length).toBeGreaterThan(0)
      expect(rectsDe(zona, 'punteado').length).toBeGreaterThan(0)
    }
    if (MARCAS[numero - 1] === 'mezcla') {
      // Todo mezclado: dentro de la zona están los cuatro anillos, y los contornos punteados.
      for (const tinta of ['dominio', 'casos-de-uso', 'adapters', 'frameworks', 'punteado']) {
        expect(rectsDe(zona, tinta).length, tinta).toBeGreaterThan(0)
      }
    }
  })

  it('solo_el_calabozo_4_tiene_una_flecha_al_reves', () => {
    for (const numero of [1, 2, 3, 4, 5, 6]) {
      const { container, unmount } = render(<DiagramaDeCapas calabozo={numero} />)
      expect(rectsDe(container, 'contraflecha').length > 0, `calabozo ${numero}`).toBe(numero === 4)
      unmount()
    }
  })

  it.each([1, 2, 3, 5])('la_leyenda_del_calabozo_%i_marca_aca_en_su_anillo', (numero) => {
    const { container } = dibujar(numero)
    const leyenda = container.querySelector('.capas__leyenda')!

    const marcadas = [...leyenda.querySelectorAll('[data-capa]')].filter((fila) => within(fila as HTMLElement).queryByText('acá'))
    expect(marcadas.map((fila) => fila.getAttribute('data-capa'))).toEqual([ZONAS[numero - 1]])
  })

  it.each([4, 6])('la_leyenda_del_calabozo_%i_no_marca_un_solo_anillo', (numero) => {
    const { container } = dibujar(numero)

    expect(within(container.querySelector('.capas__leyenda') as HTMLElement).queryByText('acá')).not.toBeInTheDocument()
  })

  it.each([1, 2, 3, 4, 5, 6])('la_regla_de_las_flechas_lleva_aca_solo_en_el_calabozo_4_y_la_leyenda_todo_solo_en_el_6_(%i)', (numero) => {
    const { container } = dibujar(numero)
    const regla = screen.getByText(REGLA_DE_DEPENDENCIA).closest('p')!
    const leyenda = container.querySelector('.capas__leyenda') as HTMLElement

    expect(within(regla).queryByText('acá') !== null).toBe(numero === 4)
    expect(within(leyenda).queryByText('todo') !== null).toBe(numero === 6)
  })

  it('la_leyenda_nombra_los_cuatro_anillos_del_centro_hacia_afuera', () => {
    const { container } = dibujar(1)
    const filas = [...container.querySelectorAll('.capas__leyenda [data-capa]')]

    expect(filas.map((f) => f.getAttribute('data-capa'))).toEqual(CAPAS.map((c) => c.id))
    filas.forEach((fila, i) => {
      expect(fila).toHaveTextContent(CAPAS[i].nombre)
      expect(fila).toHaveTextContent(CAPAS[i].detalle)
    })
  })

  it('dibuja_los_cuatro_anillos_las_flechas_hacia_adentro_y_su_explicacion_como_texto', () => {
    // En el calabozo 4 lo resaltado es una flecha: los cuatro anillos se ven con su color.
    const { container, imagen } = dibujar(4)

    for (const tinta of ['dominio', 'casos-de-uso', 'adapters', 'frameworks', 'flecha']) {
      expect(rectsDe(imagen, tinta).length, tinta).toBeGreaterThan(0)
    }
    expect(imagen).toHaveAttribute('shape-rendering', 'crispEdges')
    // La explicación de las flechas es texto de la página, no solo parte del dibujo.
    const regla = screen.getByText(REGLA_DE_DEPENDENCIA)
    expect(regla).toBeVisible()
    expect(imagen).not.toContainElement(regla)
    expect(container.querySelector('figcaption')).toContainElement(regla)
  })

  it('las_letras_del_dibujo_son_las_iniciales_de_los_anillos', () => {
    const { imagen } = dibujar(3)

    expect([...imagen.querySelectorAll('text')].map((t) => t.textContent)).toEqual(['D', 'C', 'A', 'F'])
  })

  it.each([0, 7, -1, 2.5, Number.NaN])('un_calabozo_fuera_de_rango_%s_dibuja_las_capas_sin_resaltar_nada', (numero) => {
    const { container, imagen } = dibujar(numero)

    expect(container.querySelector('[data-zona]')).toBeNull()
    expect(screen.queryByRole('heading', { name: 'En este calabozo' })).not.toBeInTheDocument()
    expect(screen.getByText(REGLA_DE_DEPENDENCIA)).toBeVisible()
    expect(rectsDe(imagen, 'dominio').length).toBeGreaterThan(0)
    expect(imagen).toHaveAccessibleDescription(expect.not.stringContaining('Resaltado'))
  })
})
