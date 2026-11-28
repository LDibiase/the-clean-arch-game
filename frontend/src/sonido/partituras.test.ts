import { describe, expect, it } from 'vitest'
import { EFECTOS, duracionDe } from './efectos'
import { ajusteDeCalabozo, claseDe, compilar, leerVoz, midiDe } from './notacion'
import { PARTITURAS } from './partituras'
import type { ClaveDeTema, Efecto, Partitura } from './tipos'

const CLAVES = Object.keys(PARTITURAS) as ClaveDeTema[]
const CALABOZOS = [1, 2, 3, 4, 5, 6]
const DEL_CALABOZO: ClaveDeTema[] = ['sala', 'combate', 'boss']
const C2 = midiDe('C2')
const C4 = midiDe('C4')
const C6 = midiDe('C6')

/** Los calabozos en que suena cada tema: los del calabozo bajan con la profundidad; título y final, no. */
function calabozosDe(clave: ClaveDeTema): (number | undefined)[] {
  return DEL_CALABOZO.includes(clave) ? CALABOZOS : [undefined]
}

function pasosPorCompas(partitura: Partitura): number {
  return partitura.pulsosPorCompas * partitura.pasosPorPulso
}

/** La altura que suena en cada paso de una voz (null en los silencios), para una vuelta entera. */
function alturasPorPaso(partitura: Partitura, voz: number): (number | null)[] {
  const { notas, compases } = leerVoz(partitura.voces[voz].notas)
  const alturas: (number | null)[] = Array.from({ length: compases.length * pasosPorCompas(partitura) }, () => null)
  for (const nota of notas) {
    for (let paso = nota.paso; paso < nota.paso + nota.pasos; paso++) alturas[paso] = nota.midi
  }
  return alturas
}

describe('partituras', () => {
  it('estan_los_cinco_temas', () => {
    expect(CLAVES.sort()).toEqual(['boss', 'combate', 'final', 'sala', 'titulo'])
  })

  describe.each(CLAVES)('%s', (clave) => {
    const partitura = PARTITURAS[clave]
    const largo = pasosPorCompas(partitura)

    it('cada_compas_de_cada_voz_dura_lo_que_marca_el_compas_y_todas_las_voces_tienen_los_mismos_compases', () => {
      const compasesPorVoz = partitura.voces.map((voz) => leerVoz(voz.notas).compases)
      for (const [i, compases] of compasesPorVoz.entries()) {
        expect(compases, `${partitura.voces[i].papel}`).toEqual(compases.map(() => largo))
        expect(compases).toHaveLength(compasesPorVoz[0].length)
      }
      expect(compasesPorVoz[0].length).toBeGreaterThanOrEqual(8)
    })

    it('todas_las_notas_son_de_su_escala', () => {
      const escala = new Set(partitura.escala.map(claseDe))
      for (const voz of partitura.voces) {
        for (const nota of leerVoz(voz.notas).notas) {
          if (nota.midi !== null) expect(escala, `${voz.papel}: ${nota.midi}`).toContain(nota.midi % 12)
        }
      }
    })

    it('la_melodia_va_de_C4_a_C6_y_el_bajo_no_baja_de_C2_en_todos_los_calabozos', () => {
      for (const calabozo of calabozosDe(clave)) {
        const compilado = compilar(partitura, calabozo)
        for (const evento of compilado.eventos) {
          if (evento.midi === null) continue
          const papel = partitura.voces[evento.voz].papel
          if (papel === 'melodia') {
            expect(evento.midi, `calabozo ${calabozo}`).toBeGreaterThanOrEqual(C4)
            expect(evento.midi, `calabozo ${calabozo}`).toBeLessThanOrEqual(C6)
          }
          if (papel === 'bajo') expect(evento.midi, `calabozo ${calabozo}`).toBeGreaterThanOrEqual(C2)
        }
      }
    })

    it('las_voces_no_se_cruzan_la_de_arriba_siempre_suena_mas_aguda', () => {
      const conAltura = partitura.voces.map((voz, i) => ({ voz, i })).filter(({ voz }) => voz.papel !== 'percusion')
      const alturas = conAltura.map(({ i }) => alturasPorPaso(partitura, i))
      for (let arriba = 0; arriba < alturas.length; arriba++) {
        for (let abajo = arriba + 1; abajo < alturas.length; abajo++) {
          alturas[arriba].forEach((alta, paso) => {
            const baja = alturas[abajo][paso]
            if (alta !== null && baja !== null) {
              expect(alta, `${conAltura[arriba].voz.papel} sobre ${conAltura[abajo].voz.papel}, paso ${paso}`).toBeGreaterThan(baja)
            }
          })
        }
      }
    })

    it('la_melodia_respira_tiene_silencios', () => {
      const melodia = partitura.voces.findIndex((voz) => voz.papel === 'melodia')
      const alturas = alturasPorPaso(partitura, melodia)
      const silencios = alturas.filter((altura) => altura === null).length
      expect(silencios / alturas.length).toBeGreaterThanOrEqual(clave === 'sala' ? 0.3 : 0.1)
    })

    it('el_bajo_empieza_en_la_tonica_y_la_vuelta_cierra_en_la_tonica_o_llevandola_a_ella', () => {
      const bajo = partitura.voces.findIndex((voz) => voz.papel === 'bajo')
      const notas = leerVoz(partitura.voces[bajo].notas).notas
      const tonica = claseDe(partitura.tonica)
      const dominante = (tonica + 7) % 12
      const sensible = (tonica + 11) % 12
      expect(notas[0].midi! % 12).toBe(tonica)
      expect([tonica, dominante, sensible]).toContain(notas.at(-1)!.midi! % 12)
    })

    it('ningun_tema_es_tan_corto_que_canse_ni_tan_rapido_que_apure', () => {
      const compilado = compilar(partitura)
      const segundosPorVuelta = compilado.pasosPorVuelta * compilado.segundosPorPaso
      expect(segundosPorVuelta).toBeGreaterThanOrEqual(15)
      expect(partitura.pulsosPorMinuto).toBeLessThanOrEqual(120)
    })
  })

  it('cada_calabozo_suena_un_poco_mas_grave_y_un_poco_mas_lento_que_el_anterior', () => {
    for (const clave of DEL_CALABOZO) {
      for (const calabozo of CALABOZOS.slice(1)) {
        const anterior = compilar(PARTITURAS[clave], calabozo - 1)
        const este = compilar(PARTITURAS[clave], calabozo)
        expect(este.segundosPorPaso).toBeGreaterThan(anterior.segundosPorPaso)
        este.eventos.forEach((evento, i) => {
          if (evento.midi !== null) expect(evento.midi).toBe(anterior.eventos[i].midi! - 1)
        })
      }
    }
    expect(ajusteDeCalabozo(6)).toEqual({ semitonos: -5, tempo: expect.closeTo(0.8, 5) })
  })

  it('un_numero_de_calabozo_fuera_de_rango_no_lleva_la_musica_a_extremos', () => {
    expect(ajusteDeCalabozo(0)).toEqual(ajusteDeCalabozo(1))
    expect(ajusteDeCalabozo(40)).toEqual(ajusteDeCalabozo(6))
    expect(ajusteDeCalabozo(undefined)).toEqual({ semitonos: 0, tempo: 1 })
  })

  it('el_combate_usa_la_tonalidad_de_la_sala_y_un_pulso_mas_firme', () => {
    expect(PARTITURAS.combate.tonica).toBe(PARTITURAS.sala.tonica)
    expect(PARTITURAS.combate.pulsosPorMinuto).toBeGreaterThan(PARTITURAS.sala.pulsosPorMinuto)
    expect(PARTITURAS.combate.voces.some((voz) => voz.papel === 'percusion')).toBe(true)
  })

  it('el_boss_tiene_la_melodia_mas_grave_que_el_combate', () => {
    const promedio = (clave: ClaveDeTema) => {
      const alturas = compilar(PARTITURAS[clave], 1)
        .eventos.filter((e) => PARTITURAS[clave].voces[e.voz].papel === 'melodia')
        .map((e) => e.midi!)
      return alturas.reduce((a, b) => a + b, 0) / alturas.length
    }
    expect(promedio('boss')).toBeLessThan(promedio('combate') - 3)
  })
})

describe('leerVoz', () => {
  it('lee_notas_duraciones_silencios_y_golpes', () => {
    expect(leerVoz('A4:2 . C#5 | x:3 o')).toEqual({
      notas: [
        { paso: 0, pasos: 2, midi: 69, golpe: null },
        { paso: 3, pasos: 1, midi: 73, golpe: null },
        { paso: 4, pasos: 3, midi: null, golpe: 'x' },
        { paso: 7, pasos: 1, midi: null, golpe: 'o' },
      ],
      compases: [4, 4],
    })
  })

  it('una_nota_mal_escrita_es_un_error_al_cargar_no_un_silencio', () => {
    expect(() => leerVoz('H4')).toThrow(/H4/)
    expect(() => leerVoz('A4:0')).toThrow(/A4:0/)
  })

  it('bemoles_y_sostenidos', () => {
    expect(midiDe('Bb2')).toBe(midiDe('A#2'))
    expect(midiDe('C4')).toBe(60)
  })
})

describe('efectos', () => {
  const EFECTOS_CORTOS: Efecto[] = ['critico', 'parcial', 'error', 'vencido']

  it.each(EFECTOS_CORTOS)('%s dura como mucho 400 ms', (efecto) => {
    expect(duracionDe(efecto)).toBeLessThanOrEqual(0.4)
  })

  it('las_dos_fanfarrias_son_cortas', () => {
    expect(duracionDe('calabozoSuperado')).toBeLessThanOrEqual(1.5)
    expect(duracionDe('derrota')).toBeLessThanOrEqual(1)
  })

  it('el_parcial_es_mas_corto_y_mas_suave_que_el_critico', () => {
    const volumen = (efecto: Efecto) => Math.max(...EFECTOS[efecto].map((n) => n.volumen))
    expect(duracionDe('parcial')).toBeLessThan(duracionDe('critico'))
    expect(volumen('parcial')).toBeLessThan(volumen('critico'))
  })

  it('el_error_es_grave_y_baja_la_derrota_cae_y_el_vencido_sube', () => {
    const alturas = (efecto: Efecto) => EFECTOS[efecto].filter((n) => n.timbre !== 'triangulo').map((n) => midiDe(n.nota))
    expect(Math.max(...EFECTOS.error.map((n) => midiDe(n.nota)))).toBeLessThan(C4)
    for (const nota of EFECTOS.error) expect(midiDe(nota.hasta!)).toBeLessThan(midiDe(nota.nota))
    const derrota = alturas('derrota')
    expect(derrota).toEqual([...derrota].sort((a, b) => b - a))
    const vencido = alturas('vencido')
    expect(vencido).toEqual([...vencido].sort((a, b) => a - b))
  })

  it('ningun_efecto_chilla', () => {
    for (const notas of Object.values(EFECTOS)) {
      for (const nota of notas) expect(midiDe(nota.nota)).toBeLessThanOrEqual(midiDe('E6'))
    }
  })
})
