// @vitest-environment node
/// <reference types="node" />
import { readFileSync } from 'node:fs'
import { describe, expect, it } from 'vitest'
import { ACENTOS } from '../sprites/definiciones'

// Vitest no carga el CSS en los tests: se lee el archivo tal cual.
const leer = (archivo: string) => readFileSync(new URL(archivo, import.meta.url), 'utf8')
const base = leer('./base.css')
const juego = leer('./juego.css')

/** El cuerpo de la regla que empieza en una línea con exactamente `selector {`. */
function regla(css: string, selector: string): string {
  const inicio = css.indexOf(`\n${selector} {`)
  expect(inicio, `falta la regla ${selector}`).toBeGreaterThanOrEqual(0)
  return css.slice(inicio, css.indexOf('}', inicio))
}

/** Las reglas que no son pasos de un @keyframes, como [selector, cuerpo]. */
function reglas(css: string): [string, string][] {
  return [...css.matchAll(/([^{}]+)\{([^{}]*)\}/g)]
    .map(([, selector, cuerpo]): [string, string] => [selector.replace(/\/\*[\s\S]*?\*\//g, '').trim(), cuerpo])
    .filter(([selector]) => !/^(from|to|\d+%)/.test(selector))
}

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

  it('los_acentos_de_los_sprites_son_los_de_cada_calabozo_en_el_css', () => {
    for (let numero = 1; numero <= 6; numero++) {
      const tema = regla(base, `[data-calabozo='${numero}']`)
      expect(/--color-acento-calabozo: (#[0-9a-f]{6});/.exec(tema)?.[1], `calabozo ${numero}`).toBe(ACENTOS[numero])
    }
  })

  it('cada_estado_animado_usa_su_animacion', () => {
    expect(regla(juego, '.retrato--combate > .sprite')).toMatch(/animation: respirar /)
    expect(regla(juego, '.retrato--golpeado')).toMatch(/animation:\s*sacudida [^;]*,\s*destello /)
    expect(regla(juego, '.retrato--vencido > .sprite')).toMatch(/animation: desvanecer /)
    expect(regla(juego, '.corazon--perdido')).toMatch(/animation: parpadeo /)
    expect(regla(juego, '.vida__relleno')).toMatch(/transition: width /)
  })

  it('el_enemigo_vencido_queda_apagado_aunque_no_haya_animacion', () => {
    // Con prefers-reduced-motion no corre `desvanecer`: el estado final está en la regla misma.
    const vencido = regla(juego, '.retrato--vencido > .sprite')
    expect(vencido).toMatch(/opacity: 0\.35;/)
    expect(vencido).toMatch(/filter: grayscale\(1\);/)
  })

  it('un_hechizo_deshabilitado_se_distingue_sin_depender_del_color', () => {
    // Mientras hay un pedido en vuelo (hasta 15 s) los hechizos se deshabilitan: borde punteado, no solo más apagado.
    expect(regla(juego, '.boton--hechizo:disabled')).toMatch(/border-style: dashed;/)
  })

  it('ningun_texto_se_atenua_con_opacity', () => {
    // Opacity solo sobre sprites (el parpadeo del corazón la anima en su @keyframes, sobre un ícono
    // decorativo con su texto al lado): atenuar un bloque con texto baja su contraste por debajo de AA.
    const conOpacity = [...reglas(base), ...reglas(juego)]
      .filter(([, cuerpo]) => /(^|[\s;])opacity:/.test(cuerpo))
      .map(([selector]) => selector)
    expect(conOpacity.length).toBeGreaterThan(0)
    for (const selector of conOpacity) {
      expect(selector, selector).toMatch(/\.sprite$/)
    }
  })
})
