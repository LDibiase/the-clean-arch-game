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

/** Contraste WCAG entre dos colores #rrggbb. */
function contraste(a: string, b: string): number {
  const canal = (c: number) => (c / 255 <= 0.04045 ? c / 255 / 12.92 : ((c / 255 + 0.055) / 1.055) ** 2.4)
  const luminancia = (hex: string) => {
    const n = parseInt(hex.slice(1), 16)
    return 0.2126 * canal(n >> 16) + 0.7152 * canal((n >> 8) & 255) + 0.0722 * canal(n & 255)
  }
  const [clara, oscura] = [luminancia(a), luminancia(b)].sort((x, y) => y - x)
  return (clara + 0.05) / (oscura + 0.05)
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

  it('el_boton_de_sonido_queda_fijo_en_una_esquina_mide_al_menos_44px_y_se_ve_el_foco', () => {
    const boton = regla(juego, '.boton-sonido')
    expect(boton).toMatch(/position: fixed;/)
    expect(boton).toMatch(/right: /)
    expect(boton).toMatch(/bottom: /)
    expect(boton).toMatch(/width: var\(--alto-minimo-toque\);/)
    expect(boton).toMatch(/height: var\(--alto-minimo-toque\);/)
    // El foco usa el contorno global de :focus-visible: nada lo apaga.
    expect(juego).not.toMatch(/\.boton-sonido[^{]*\{[^}]*outline: none/)
  })

  it('el_final_de_cada_pantalla_deja_lugar_al_boton_de_sonido', () => {
    // Al llegar al final de la página, lo último (casi siempre un botón) no queda debajo del botón fijo.
    expect(regla(base, '.pantalla')).toMatch(/padding-bottom: calc\(var\(--espacio-4\) \+ var\(--alto-minimo-toque\)/)
  })

  it('la_introduccion_y_el_diagrama_de_capas_van_apilados_y_en_escritorio_lado_a_lado', () => {
    expect(regla(juego, '.sala__presentacion')).toMatch(/flex-direction: column;/)
    const escritorio = [...juego.matchAll(/@media \(min-width: 900px\) \{([\s\S]*?)\n\}/g)]
      .map(([, cuerpo]) => cuerpo)
      .find((cuerpo) => cuerpo.includes('.sala__presentacion {'))
    expect(escritorio, 'falta .sala__presentacion en escritorio').toBeDefined()
    const enEscritorio = escritorio!.slice(escritorio!.indexOf('.sala__presentacion {'))
    expect(enEscritorio).toMatch(/display: grid;/)
    expect(enEscritorio).toMatch(/grid-template-columns: minmax\(0, 1fr\) /)
  })

  it('el_diagrama_de_capas_nunca_es_mas_ancho_que_su_tarjeta', () => {
    // Con más relleno o con zoom, el dibujo se achica en vez de desbordar; conserva su proporción.
    const svg = regla(juego, '.capas__svg')
    expect(svg).toMatch(/max-width: 100%;/)
    expect(svg).toMatch(/height: auto;/)
  })

  it('lo_resaltado_en_el_diagrama_de_capas_lleva_el_acento_del_calabozo', () => {
    expect(juego).toMatch(
      /\n\.capas__tinta--acento,\n\.capas__tinta--punteado,\n\.capas__tinta--contraflecha \{\n {2}fill: var\(--color-acento-calabozo\);/,
    )
    expect(regla(juego, '.capas__tinta--raya')).toMatch(/fill: color-mix\(in srgb, var\(--color-acento-calabozo\) /)
  })

  it('los_colores_del_diagrama_de_capas_contrastan', () => {
    const capas = regla(juego, '.capas')
    const color = (variable: string) => {
      const valor = new RegExp(`${variable}: (#[0-9a-f]{6});`).exec(capas)?.[1]
      expect(valor, variable).toBeDefined()
      return valor!
    }
    const linea = color('--capa-linea')
    const anillos = ['--capa-dominio', '--capa-casos-de-uso', '--capa-adapters', '--capa-frameworks'].map(color)
    // Las letras del dibujo (texto) y los contornos entre anillos van con --capa-linea; las flechas, claras, con contorno.
    for (const anillo of anillos) expect(contraste(linea, anillo), anillo).toBeGreaterThanOrEqual(4.5)
    expect(contraste(color('--capa-flecha'), linea)).toBeGreaterThanOrEqual(4.5)
    for (let numero = 1; numero <= 6; numero++) {
      const tema = regla(base, `[data-calabozo='${numero}']`)
      const fondo = /--color-fondo: (#[0-9a-f]{6});/.exec(tema)![1]
      const superficie = /--color-superficie: (#[0-9a-f]{6});/.exec(tema)![1]
      // El anillo de afuera se despega del fondo de la tarjeta (borde de un gráfico: 3:1).
      expect(contraste(anillos[3], superficie), `calabozo ${numero}`).toBeGreaterThanOrEqual(3)
      expect(contraste(anillos[3], fondo), `calabozo ${numero}`).toBeGreaterThanOrEqual(3)
      // Las letras sobre la placa resaltada, que lleva el acento del calabozo.
      expect(contraste(linea, ACENTOS[numero]), `calabozo ${numero}`).toBeGreaterThanOrEqual(4.5)
    }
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
