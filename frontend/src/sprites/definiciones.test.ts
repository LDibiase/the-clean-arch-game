// @vitest-environment node
/// <reference types="node" />
import { readdirSync, readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'
import { sprites } from './definiciones'

const CONTENIDO = fileURLToPath(new URL('../../../backend/adapters/src/main/resources/contenido/', import.meta.url))

interface EnemigoDelContenido {
  id: string
  tipo: string
}

/**
 * Los enemigos tal como los declara el contenido del backend. Las líneas `- id: cN-...` son de
 * enemigos o de situaciones; las de situaciones terminan en `-<número>` (`c1-slime-sql-2`).
 */
function enemigosDelContenido(): EnemigoDelContenido[] {
  return readdirSync(CONTENIDO)
    .filter((archivo) => /^calabozo-\d+\.yaml$/.test(archivo))
    .flatMap((archivo) => {
      const texto = readFileSync(CONTENIDO + archivo, 'utf8')
      return [...texto.matchAll(/^\s*- id: (c\d+-[\w-]+)\s*$/gm)]
        .filter(([, id]) => !/-\d+$/.test(id))
        .map((linea) => {
          const resto = texto.slice(linea.index + linea[0].length)
          return { id: linea[1], tipo: /^\s*tipo: (\w+)/m.exec(resto)![1] }
        })
    })
}

const ENEMIGOS = enemigosDelContenido()
const IDS = Object.keys(sprites)

function medidas(id: string): string {
  const { filas } = sprites[id]
  return `${filas[0].length}x${filas.length}`
}

describe('definiciones de sprites', () => {
  it.each(IDS)('todas_las_filas_de_un_sprite_tienen_el_mismo_ancho: %s', (id) => {
    const { filas } = sprites[id]

    expect(new Set(filas.map((fila) => fila.length)).size).toBe(1)
  })

  it.each(IDS)('todo_caracter_usado_esta_en_la_paleta: %s', (id) => {
    const { paleta, filas } = sprites[id]

    const usados = new Set(filas.join('').replaceAll('.', ''))
    expect([...usados].filter((caracter) => !Object.hasOwn(paleta, caracter))).toEqual([])
  })

  it.each(IDS)('ningun_sprite_usa_mas_de_8_colores: %s', (id) => {
    expect(Object.keys(sprites[id].paleta).length).toBeLessThanOrEqual(8)
  })

  it('hay_sprite_para_cada_enemigo_del_juego', () => {
    // Seis calabozos de tres enemigos: si la lectura del contenido falla, esto lo avisa.
    expect(ENEMIGOS).toHaveLength(18)
    expect(ENEMIGOS.map((e) => e.id).filter((id) => !IDS.includes(id))).toEqual([])
  })

  it('no_sobra_ningun_sprite_salvo_el_heroe_y_el_de_reserva', () => {
    const conocidos = new Set(['heroe', 'desconocido', ...ENEMIGOS.map((e) => e.id)])

    expect(IDS.filter((id) => !conocidos.has(id))).toEqual([])
  })

  it.each(ENEMIGOS)('los_jefes_miden_32x32_y_los_menores_16x16_o_24x24: $id', ({ id, tipo }) => {
    if (tipo === 'MENOR') {
      expect(['16x16', '24x24']).toContain(medidas(id))
    } else {
      expect(medidas(id)).toBe('32x32')
    }
  })
})
