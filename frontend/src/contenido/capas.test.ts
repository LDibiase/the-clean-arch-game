// @vitest-environment node
import { describe, expect, it } from 'vitest'
import { CAPAS, problemaDelCalabozo, problemas, REGLA_DE_DEPENDENCIA } from './capas'

describe('capas', () => {
  it('los_cuatro_anillos_van_del_centro_hacia_afuera', () => {
    expect(CAPAS.map((c) => c.nombre)).toEqual(['Dominio', 'Casos de uso', 'Adapters', 'Frameworks y drivers'])
    expect(CAPAS.map((c) => c.id)).toEqual(['dominio', 'casos-de-uso', 'adapters', 'frameworks'])
    expect(CAPAS[0].detalle).toBe('entidades y reglas')
    expect(CAPAS[2].detalle).toBe('web, persistencia')
    expect(CAPAS[3].detalle).toBe('Spring, la base, HTTP')
    // La letra de cada anillo en el dibujo es la inicial de su nombre.
    for (const capa of CAPAS) expect(capa.nombre.startsWith(capa.letra), capa.id).toBe(true)
  })

  it('la_regla_de_dependencia_dice_hacia_donde_apuntan_las_flechas', () => {
    expect(REGLA_DE_DEPENDENCIA).toBe('Las dependencias apuntan hacia adentro')
  })

  it('hay_exactamente_seis_calabozos_con_textos', () => {
    expect(Object.keys(problemas).map(Number)).toEqual([1, 2, 3, 4, 5, 6])
    for (const [numero, problema] of Object.entries(problemas)) {
      expect(problema.texto.trim(), `calabozo ${numero}`).not.toBe('')
      expect(problema.resaltado.trim(), `calabozo ${numero}`).not.toBe('')
    }
  })

  it('cada_calabozo_resalta_la_zona_acordada', () => {
    expect([1, 2, 3, 4, 5, 6].map((n) => problemas[n].zona)).toEqual([
      'adapters',
      'dominio',
      'casos-de-uso',
      'flecha',
      'frameworks',
      'todo',
    ])
  })

  it('cada_texto_nombra_la_zona_resaltada', () => {
    const nombres: Record<number, RegExp[]> = {
      1: [/anillo de adapters/, /controller/],
      2: [/dominio/, /entidades/],
      3: [/anillo de casos de uso/, /service/],
      4: [/flecha/, /casos de uso/, /persistencia/],
      5: [/anillo de frameworks/, /centro/],
      6: [/[Tt]odo el diagrama/, /de a partes/],
    }
    for (const [numero, patrones] of Object.entries(nombres)) {
      for (const patron of patrones) expect(problemas[Number(numero)].texto, `calabozo ${numero}`).toMatch(patron)
    }
  })

  it('cada_texto_tiene_a_lo_sumo_dos_frases', () => {
    for (const [numero, { texto }] of Object.entries(problemas)) {
      const frases = texto.split(/(?<=\.)\s+/)
      expect(frases.length, `calabozo ${numero}`).toBeLessThanOrEqual(2)
      for (const frase of frases) expect(frase.length, `calabozo ${numero}: ${frase}`).toBeLessThanOrEqual(140)
    }
  })

  it('el_calabozo_4_dice_hacia_donde_apunta_la_flecha_y_como_se_invierte', () => {
    expect(problemas[4].texto).toBe(
      'La flecha entre casos de uso y persistencia apunta hacia afuera: el negocio depende de la persistencia. Con un puerto declarado del lado del caso de uso, la dependencia vuelve a apuntar hacia adentro: el adapter implementa el puerto.',
    )
  })

  it('el_calabozo_6_se_ordena_de_a_partes', () => {
    expect(problemas[6].texto).toBe(
      'Todo el diagrama está mezclado: doce años de capas en un mismo bloque. Se ordena de a partes, por el camino que elijas.',
    )
  })

  it('ningun_texto_nombra_un_camino_de_migracion', () => {
    // El calabozo 6 presenta los dos caminos en el juego; el diagrama no adelanta ni ordena ninguno.
    const caminos = /estrangul|refactoriz|desde adentro|gateway|m[oó]dulo/i
    for (const [numero, { texto, resaltado }] of Object.entries(problemas)) {
      expect(`${texto} ${resaltado}`, `calabozo ${numero}`).not.toMatch(caminos)
    }
  })

  it('un_calabozo_fuera_de_rango_no_tiene_problema_que_resaltar', () => {
    for (const numero of [0, 7, -1, 2.5, Number.NaN]) {
      expect(problemaDelCalabozo(numero), String(numero)).toBeNull()
    }
    expect(problemaDelCalabozo(3)).toBe(problemas[3])
  })
})
