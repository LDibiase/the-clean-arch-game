// @vitest-environment node
/// <reference types="node" />
import { readFileSync } from 'node:fs'
import { describe, expect, it } from 'vitest'

// Vitest no carga el CSS en los tests: se lee el archivo tal cual.
const leer = (archivo: string) => readFileSync(new URL(archivo, import.meta.url), 'utf8')
const base = leer('./base.css')
const juego = leer('./juego.css')

describe('estilos', () => {
  it('con_menos_movimiento_se_apagan_las_animaciones_y_las_transiciones', () => {
    const regla = /@media \(prefers-reduced-motion: reduce\) \{([\s\S]*?)\n\}/.exec(base)

    expect(regla?.[1]).toMatch(/animation: none !important;/)
    expect(regla?.[1]).toMatch(/transition: none !important;/)
  })

  it('las_animaciones_del_combate_estan_definidas', () => {
    for (const nombre of ['respirar', 'sacudida', 'destello', 'desvanecer', 'parpadeo']) {
      expect(juego).toContain(`@keyframes ${nombre} {`)
    }
  })

  it('cada_calabozo_tiene_su_fondo_sus_juntas_su_superficie_y_su_acento', () => {
    for (let numero = 1; numero <= 6; numero++) {
      const tema = new RegExp(`\\[data-calabozo='${numero}'\\] \\{([^}]*)\\}`).exec(base)?.[1] ?? ''
      for (const variable of ['--color-fondo', '--color-junta', '--color-superficie', '--color-acento-calabozo']) {
        expect(tema, `calabozo ${numero}`).toContain(`${variable}: #`)
      }
    }
  })
})
