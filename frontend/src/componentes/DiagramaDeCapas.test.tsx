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

  it.each([1, 2, 3, 4, 5, 6])('el_texto_alternativo_del_calabozo_%i_dice_lo_mismo_que_el_dibujo', (numero) => {
    const { imagen } = dibujar(numero)

    expect(imagen).toHaveAccessibleName('Diagrama de capas')
    const descripcion = document.getElementById(imagen.getAttribute('aria-describedby')!)!.textContent!
    expect(imagen).toHaveAccessibleDescription(descripcion)
    const posiciones = CAPAS.map((c) => descripcion.indexOf(c.nombre))
    expect(posiciones.every((p) => p >= 0)).toBe(true)
    expect([...posiciones].sort((a, b) => a - b)).toEqual(posiciones)
    expect(descripcion).toContain(REGLA_DE_DEPENDENCIA.toLowerCase())
    expect(descripcion).toContain(problemas[numero].resaltado)
    expect(descripcion).toContain(problemas[numero].texto)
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
