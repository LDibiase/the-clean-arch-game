// @vitest-environment node
/// <reference types="node" />
import { existsSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'
import { finales, mapaDelTesoro, tarjetasDeCamino } from './finales'

const RAIZ = fileURLToPath(new URL('../../../', import.meta.url))

describe('finales', () => {
  const [e, r] = [finales.ESTRANGULAR, finales.REFACTOR_INTERNO]
  const proporcion = (a: string, b: string) => Math.max(a.length, b.length) / Math.min(a.length, b.length)

  it('cada_camino_tiene_tres_ganancias_y_tres_costos', () => {
    for (const final of Object.values(finales)) {
      expect(final.seGana).toHaveLength(3)
      expect(final.sePaga).toHaveLength(3)
    }
  })

  it('cada_item_pesa_parecido_al_de_la_misma_posicion_del_otro_camino', () => {
    for (const lista of ['seGana', 'sePaga'] as const) {
      for (let i = 0; i < 3; i++) {
        expect(proporcion(e[lista][i], r[lista][i]), `${lista}[${i}]`).toBeLessThan(1.5)
      }
    }
    expect(proporcion(e.texto, r.texto)).toBeLessThan(1.25)
    expect(proporcion(e.titulo, r.titulo)).toBeLessThan(1.6)
  })

  it('las_tarjetas_de_camino_son_de_largo_parecido', () => {
    const [te, tr] = [tarjetasDeCamino.ESTRANGULAR, tarjetasDeCamino.REFACTOR_INTERNO]
    expect(proporcion(te.queEs, tr.queEs)).toBeLessThan(1.3)
    expect(proporcion(te.queCuesta, tr.queCuesta)).toBeLessThan(1.5)
  })

  const textosDe = (c: 'ESTRANGULAR' | 'REFACTOR_INTERNO') =>
    [finales[c].titulo, finales[c].texto, ...finales[c].seGana, ...finales[c].sePaga, ...Object.values(tarjetasDeCamino[c])].join('\n')

  it('ningun_texto_compara_ni_valora_un_camino_sobre_el_otro', () => {
    const valorativas = /\b(mejor(es)?|peor(es)?|recomend\w*|ideal|conviene|correcto|incorrecto|superior|ventaja|más (seguro|rápido|limpio|fácil|simple|barato|prolijo)|de verdad)\b/i
    for (const c of ['ESTRANGULAR', 'REFACTOR_INTERNO'] as const) {
      expect(textosDe(c)).not.toMatch(valorativas)
    }
  })

  it('cada_texto_habla_solo_de_su_propio_camino', () => {
    expect(textosDe('ESTRANGULAR')).not.toMatch(/refactor|desde adentro|módulo/i)
    expect(textosDe('REFACTOR_INTERNO')).not.toMatch(/estrangul|gateway|relay|sistema nuevo/i)
  })

  it('no_traduce_terminos_tecnicos', () => {
    expect(textosDe('ESTRANGULAR')).not.toMatch(/relevo|puerta de entrada/i)
    expect(textosDe('ESTRANGULAR')).toMatch(/gateway/)
    expect(textosDe('ESTRANGULAR')).toMatch(/relay/)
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
