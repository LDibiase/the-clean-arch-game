// @vitest-environment node
/// <reference types="node" />
import { existsSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'
import { finales, mapaDelTesoro, tarjetasDeCamino } from './finales'

const RAIZ = fileURLToPath(new URL('../../../', import.meta.url))

describe('finales', () => {
  it('cada_camino_tiene_tres_ganancias_y_tres_costos_de_peso_parecido', () => {
    for (const final of Object.values(finales)) {
      expect(final.seGana).toHaveLength(3)
      expect(final.sePaga).toHaveLength(3)
    }
    const largo = (xs: string[]) => xs.join('').length
    const [e, r] = [finales.ESTRANGULAR, finales.REFACTOR_INTERNO]
    for (const [a, b] of [
      [e.seGana, r.seGana],
      [e.sePaga, r.sePaga],
    ]) {
      expect(Math.abs(largo(a) - largo(b)) / Math.max(largo(a), largo(b))).toBeLessThan(0.25)
    }
    expect(Math.abs(e.texto.length - r.texto.length)).toBeLessThan(80)
  })

  it('las_tarjetas_de_camino_son_de_largo_parecido', () => {
    const [e, r] = [tarjetasDeCamino.ESTRANGULAR, tarjetasDeCamino.REFACTOR_INTERNO]
    expect(Math.abs(e.queEs.length - r.queEs.length)).toBeLessThan(20)
    expect(Math.abs(e.queCuesta.length - r.queCuesta.length)).toBeLessThan(20)
  })
})

describe('mapaDelTesoro', () => {
  it('tiene_seis_filas_con_los_nombres_exactos_de_los_jefes', () => {
    expect(mapaDelTesoro.map((f) => f.boss)).toEqual([
      'El Controller Obeso',
      'El Espectro Anémico',
      'El Service de Mil Cabezas',
      'El Dragón de la Base de Datos',
      'El Golem del Framework',
      'El Monolito',
    ])
  })

  it('cada_ruta_de_backend_existe_en_el_repositorio', () => {
    const rutas = mapaDelTesoro.flatMap((f) => f.rutas).filter((r) => r.startsWith('backend/'))

    expect(rutas).toHaveLength(6)
    for (const ruta of rutas) {
      expect(existsSync(`${RAIZ}${ruta}`), ruta).toBe(true)
    }
  })

  it('las_rutas_de_ejemplo_migracion_son_exactamente_las_tres_acordadas', () => {
    const rutas = mapaDelTesoro.flatMap((f) => f.rutas).filter((r) => r.startsWith('ejemplo-migracion'))

    expect(rutas).toEqual(['ejemplo-migracion/antes', 'ejemplo-migracion/despues', 'ejemplo-migracion/README.md'])
  })

  it('cada_fila_dice_que_mirar', () => {
    for (const fila of mapaDelTesoro) {
      expect(fila.rutas.length).toBeGreaterThan(0)
      expect(fila.concepto).not.toBe('')
      expect(fila.queMirar).not.toBe('')
    }
  })
})
