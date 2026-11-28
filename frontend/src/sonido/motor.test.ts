import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  ContextoFalso,
  GananciaFalsa,
  FuenteDeBufferFalsa,
  OsciladorFalso,
  ParamFalso,
  fabricaFalsa,
  maestroDe,
  notasDe,
  saltosDe,
  valorFinal,
  type NotaProgramada,
} from '../test/audioFalso'
import { EFECTOS } from './efectos'
import { MEZCLA, PROGRAMACION, crearMotor, fabricaDelNavegador, type Motor } from './motor'
import { compilar, frecuenciaDe } from './notacion'
import { PARTITURAS } from './partituras'
import type { ClaveDeTema, Efecto, Tema } from './tipos'

const SALA_1: Tema = { clave: 'sala', calabozo: 1 }
const INTERVALO = PROGRAMACION.intervaloMs / 1000

function preparar() {
  const contexto = new ContextoFalso()
  const fabrica = fabricaFalsa(contexto)
  const motor = crearMotor(fabrica)
  return { contexto, fabrica, motor }
}

/** Avanza el reloj del audio y el de los temporizadores juntos, de a un intervalo del programador. */
function avanzar(contexto: ContextoFalso, segundos: number) {
  for (let t = 0; t < segundos - 1e-9; t += INTERVALO) {
    contexto.avanzar(INTERVALO)
    vi.advanceTimersByTime(PROGRAMACION.intervaloMs)
  }
}

/** Una nota con altura fija: ni el ruido ni el golpe de la percusión, que cae de tono. */
function tieneAltura(nota: NotaProgramada): boolean {
  return nota.fuente instanceof OsciladorFalso && nota.fuente.frequency.eventos.every((evento) => evento.tipo === 'fijar')
}

/** Las alturas que arrancan juntas con la primera nota de la lista. */
function primerAcorde(notas: NotaProgramada[]): number[] {
  return notas
    .filter((nota) => Math.abs(nota.inicio - notas[0].inicio) < 1e-9 && tieneAltura(nota))
    .map((nota) => nota.frecuencia!)
    .sort((a, b) => a - b)
}

/** Las notas creadas después de las primeras `cuantas` fuentes. */
function notasDesde(contexto: ContextoFalso, cuantas: number): NotaProgramada[] {
  return notasDe(contexto).filter((nota) => contexto.fuentes.indexOf(nota.fuente) >= cuantas)
}

/**
 * Avanza de a un intervalo y comprueba en cada vuelta del programador que lo nuevo arranca en el futuro y que
 * no son más notas que las que caben en una ventana.
 */
function avanzarVigilando(contexto: ContextoFalso, segundos: number, cota: number) {
  for (let t = 0; t < segundos - 1e-9; t += INTERVALO) {
    const vistas = contexto.fuentes.length
    vi.advanceTimersByTime(PROGRAMACION.intervaloMs)
    const nuevas = notasDesde(contexto, vistas)
    expect(nuevas.length).toBeLessThanOrEqual(cota)
    for (const nota of nuevas) expect(nota.inicio).toBeGreaterThanOrEqual(contexto.currentTime)
    contexto.avanzar(INTERVALO)
  }
}

/** Las frecuencias del primer paso de un tema, según su partitura. */
function primerPasoDe(clave: ClaveDeTema, calabozo?: number): number[] {
  return compilar(PARTITURAS[clave], calabozo)
    .porPaso[0].filter((evento) => evento.midi !== null)
    .map((evento) => frecuenciaDe(evento.midi!))
    .sort((a, b) => a - b)
}

/** Cuántas notas puede haber pendientes como mucho: una por voz y por paso dentro de la ventana. */
function cotaDeNotasPendientes(clave: ClaveDeTema, calabozo?: number): number {
  const compilado = compilar(PARTITURAS[clave], calabozo)
  return compilado.voces.length * (Math.ceil(PROGRAMACION.ventana / compilado.segundosPorPaso) + 1)
}

/**
 * Cuándo termina de apagarse lo último que se desvaneció colgado del maestro (la salida de una sesión de sonido).
 * Suspender antes cortaría el sonido de golpe.
 */
function finDelApagado(contexto: ContextoFalso): number {
  const maestro = maestroDe(contexto)!
  const salidas = contexto.ganancias.filter((ganancia) => ganancia.salidas.includes(maestro) && ganancia.gain.eventos.length > 0)
  for (const salida of salidas) expect(valorFinal(salida.gain, salida.gain.value)).toBe(0)
  return Math.max(...salidas.map((salida) => salida.gain.eventos.at(-1)!.tiempo))
}

function sonando(motor: Motor, contexto: ContextoFalso, tema: Tema = SALA_1) {
  motor.tocarTema(tema)
  motor.iniciar()
  avanzar(contexto, 1)
}

describe('motor de sonido', () => {
  beforeEach(() => {
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
    vi.restoreAllMocks()
    vi.unstubAllGlobals()
  })

  describe('gesto del jugador', () => {
    it('no_crea_el_contexto_antes_de_un_gesto_aunque_se_pidan_tema_y_efectos', () => {
      const { fabrica, motor } = preparar()

      motor.tocarTema(SALA_1)
      motor.tocarEfecto('critico')
      motor.silenciar(false)
      motor.pausar(false)
      vi.advanceTimersByTime(5000)

      expect(fabrica.llamadas).toBe(0)
      expect(motor.disponible).toBe(true)
    })

    it('el_primer_gesto_crea_un_solo_contexto_y_arranca_el_tema_de_la_pantalla', () => {
      const { contexto, fabrica, motor } = preparar()
      motor.tocarTema(SALA_1)

      motor.iniciar()
      motor.iniciar()
      avanzar(contexto, 1)
      motor.iniciar()

      expect(fabrica.llamadas).toBe(1)
      const notas = notasDe(contexto)
      expect(notas.length).toBeGreaterThan(0)
      expect(primerAcorde(notas)).toEqual(primerPasoDe('sala', 1).map((f) => expect.closeTo(f, 6)))
    })

    it('un_gesto_reanuda_un_contexto_que_el_navegador_dejo_suspendido', () => {
      const { contexto, motor } = preparar()
      contexto.state = 'suspended'

      motor.iniciar()

      expect(contexto.llamadas).toContain('resume')
    })

    it('un_contexto_que_arranca_suspendido_no_suena_hasta_el_gesto_y_el_gesto_lo_reanuda_una_sola_vez', () => {
      const contexto = new ContextoFalso('suspended')
      const fabrica = fabricaFalsa(contexto)
      const motor = crearMotor(fabrica)
      motor.tocarTema(SALA_1)
      avanzar(contexto, 2)
      expect(contexto.llamadas).toEqual([])
      expect(contexto.fuentes).toHaveLength(0)

      motor.iniciar()
      motor.iniciar()
      avanzar(contexto, 1)

      expect(contexto.llamadas.filter((llamada) => llamada === 'resume')).toHaveLength(1)
      expect(contexto.state).toBe('running')
      const notas = notasDe(contexto)
      expect(notas.length).toBeGreaterThan(0)
      for (const nota of notas) expect(nota.inicio).toBeGreaterThanOrEqual(0)
      expect(primerAcorde(notas)).toEqual(primerPasoDe('sala', 1).map((f) => expect.closeTo(f, 6)))
    })

    it('el_tema_pedido_despues_del_gesto_arranca_enseguida', () => {
      const { contexto, motor } = preparar()
      motor.iniciar()
      expect(notasDe(contexto)).toHaveLength(0)

      motor.tocarTema({ clave: 'titulo' })

      expect(primerAcorde(notasDe(contexto))).toEqual(primerPasoDe('titulo').map((f) => expect.closeTo(f, 6)))
    })
  })

  describe('silencio', () => {
    it('silenciado_no_crea_el_contexto_ni_programa_musica_ni_efectos', () => {
      const { contexto, fabrica, motor } = preparar()
      motor.silenciar(true)

      motor.tocarTema(SALA_1)
      motor.iniciar()
      motor.tocarEfecto('critico')
      vi.advanceTimersByTime(5000)

      expect(fabrica.llamadas).toBe(0)
      expect(contexto.fuentes).toHaveLength(0)
    })

    it('al_silenciar_deja_de_programar_se_apaga_con_rampa_y_recien_despues_suspende', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)
      const antes = contexto.fuentes.length

      motor.silenciar(true)
      expect(contexto.llamadas).not.toContain('suspend')
      avanzar(contexto, 10)
      motor.tocarEfecto('critico')
      motor.tocarTema({ clave: 'combate', calabozo: 1 })
      avanzar(contexto, 1)

      expect(contexto.fuentes).toHaveLength(antes)
      expect(contexto.llamadas.at(-1)).toBe('suspend')
      expect(contexto.suspensiones.at(-1)).toBeGreaterThanOrEqual(finDelApagado(contexto))
      for (const ganancia of contexto.ganancias) expect(saltosDe(ganancia.gain, ganancia.gain.value)).toEqual([])
    })

    it('al_volver_el_sonido_retoma_el_tema_actual_desde_el_principio', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)
      motor.silenciar(true)
      motor.tocarTema({ clave: 'combate', calabozo: 2 })
      avanzar(contexto, 3)
      const antes = contexto.fuentes.length

      motor.silenciar(false)

      expect(contexto.llamadas.at(-1)).toBe('resume')
      const nuevas = notasDesde(contexto, antes)
      expect(primerAcorde(nuevas)).toEqual(primerPasoDe('combate', 2).map((f) => expect.closeTo(f, 6)))
    })

    it('silenciar_como_primer_gesto_y_volver_el_sonido_crea_el_contexto_recien_entonces', () => {
      const { contexto, fabrica, motor } = preparar()
      motor.tocarTema(SALA_1)
      motor.silenciar(true)
      motor.iniciar()
      expect(fabrica.llamadas).toBe(0)

      motor.silenciar(false)

      expect(fabrica.llamadas).toBe(1)
      expect(notasDe(contexto).length).toBeGreaterThan(0)
    })
  })

  describe('temas', () => {
    it('al_cambiar_de_tema_el_anterior_se_desvanece_y_no_queda_programando', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)
      avanzar(contexto, 2)
      const busDeLaSala = notasDe(contexto).at(-1)!.bus as GananciaFalsa
      const cambio = contexto.currentTime

      motor.tocarTema({ clave: 'combate', calabozo: 1 })
      avanzar(contexto, 6)

      // Después del cambio, todo lo que se programa va a un solo bus, que no es el de la sala.
      const despues = notasDe(contexto).filter((nota) => nota.inicio > cambio + PROGRAMACION.ventana + 1e-6)
      expect(despues.length).toBeGreaterThan(0)
      expect(new Set(despues.map((nota) => nota.bus)).size).toBe(1)
      expect(despues[0].bus).not.toBe(busDeLaSala)
      // El bus de la sala baja a cero con una rampa, y ninguna nota suya arranca cuando ya está en silencio.
      expect(saltosDe(busDeLaSala.gain, busDeLaSala.gain.value)).toEqual([])
      expect(valorFinal(busDeLaSala.gain, busDeLaSala.gain.value)).toBe(0)
      const silencio = busDeLaSala.gain.eventos.at(-1)!.tiempo
      expect(silencio).toBeLessThanOrEqual(cambio + 0.6)
      for (const nota of notasDe(contexto).filter((n) => n.bus === busDeLaSala)) expect(nota.inicio).toBeLessThan(silencio)
    })

    it('varios_cambios_seguidos_dejan_sonando_solo_el_ultimo', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)

      motor.tocarTema({ clave: 'combate', calabozo: 1 })
      motor.tocarTema({ clave: 'boss', calabozo: 1 })
      motor.tocarTema({ clave: 'final' })
      const cambio = contexto.currentTime
      avanzar(contexto, 4)

      const despues = notasDe(contexto).filter((nota) => nota.inicio > cambio + PROGRAMACION.ventana + 1e-6)
      expect(new Set(despues.map((nota) => nota.bus)).size).toBe(1)
      const ultimo = despues[0].bus
      const otros = new Set(notasDe(contexto).map((nota) => nota.bus).filter((bus) => bus !== ultimo))
      for (const bus of otros) expect(valorFinal((bus as GananciaFalsa).gain, 1)).toBe(0)
    })

    it('pedir_el_tema_que_ya_suena_no_lo_reinicia', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)
      const bus = notasDe(contexto)[0].bus

      motor.tocarTema({ clave: 'sala', calabozo: 1 })
      avanzar(contexto, 3)

      expect(new Set(notasDe(contexto).map((nota) => nota.bus))).toEqual(new Set([bus]))
    })

    it('el_calabozo_6_suena_mas_grave_y_mas_lento_que_el_1', () => {
      const bajos = (calabozo: number) => {
        const { contexto, motor } = preparar()
        sonando(motor, contexto, { clave: 'sala', calabozo })
        avanzar(contexto, 4)
        return notasDe(contexto).filter((nota) => (nota.fuente as OsciladorFalso).type === 'triangle')
      }
      const [primero, segundo] = bajos(1)
      const [primeroHondo, segundoHondo] = bajos(6)

      expect(primeroHondo.frecuencia! / primero.frecuencia!).toBeCloseTo(2 ** (-5 / 12), 6)
      expect((segundoHondo.inicio - primeroHondo.inicio) / (segundo.inicio - primero.inicio)).toBeCloseTo(1 / 0.8, 6)
    })

    it('el_boss_no_suena_como_el_combate', () => {
      const acordes = (clave: ClaveDeTema) => {
        const { contexto, motor } = preparar()
        sonando(motor, contexto, { clave, calabozo: 1 })
        return primerAcorde(notasDe(contexto))
      }

      expect(acordes('boss')).toEqual(primerPasoDe('boss', 1).map((f) => expect.closeTo(f, 6)))
      expect(acordes('boss')).not.toEqual(acordes('combate'))
    })

    it('la_vuelta_empalma_sin_hueco_la_nota_que_sigue_al_final_cae_en_el_paso_que_toca', () => {
      const { contexto, motor } = preparar()
      const compilado = compilar(PARTITURAS.final)
      sonando(motor, contexto, { clave: 'final' })
      const vuelta = compilado.pasosPorVuelta * compilado.segundosPorPaso
      avanzar(contexto, vuelta + 1)

      const inicios = notasDe(contexto).map((nota) => nota.inicio)
      const comienzo = inicios[0]
      expect(inicios.some((inicio) => Math.abs(inicio - (comienzo + vuelta)) < 1e-6)).toBe(true)
    })
  })

  describe('programador', () => {
    it('nunca_programa_una_nota_en_el_pasado_aunque_el_temporizador_se_atrase', () => {
      const { contexto, motor } = preparar()
      motor.tocarTema({ clave: 'boss', calabozo: 1 })
      motor.iniciar()
      let vistas = contexto.fuentes.length
      for (const atraso of [0.02, 0.4, 0.05, 1.3, 0.25, 3, 0.05, 0.05, 0.9]) {
        contexto.avanzar(atraso)
        vi.advanceTimersByTime(PROGRAMACION.intervaloMs)
        for (const fuente of contexto.fuentes.slice(vistas)) expect(fuente.inicio).toBeGreaterThanOrEqual(contexto.currentTime)
        vistas = contexto.fuentes.length
      }
    })

    it('si_el_tiempo_salta_mucho_de_golpe_no_hay_rafaga_y_las_notas_pendientes_son_pocas', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto, { clave: 'combate', calabozo: 1 })
      const antes = contexto.fuentes.length
      const cota = cotaDeNotasPendientes('combate', 1)

      // Diez minutos sin que corra el temporizador (una pestaña congelada, un hilo principal ocupado).
      contexto.avanzar(600)
      avanzarVigilando(contexto, 1, cota)

      expect(notasDesde(contexto, antes).length).toBeGreaterThan(0)
      const pendientes = notasDe(contexto).filter((nota) => nota.inicio > contexto.currentTime)
      expect(pendientes.length).toBeLessThanOrEqual(cota)
    })

    it('cada_fuente_tiene_su_fin_programado_ninguna_nota_queda_colgada', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto, { clave: 'titulo' })
      motor.tocarTema({ clave: 'boss', calabozo: 3 })
      motor.tocarEfecto('calabozoSuperado')
      avanzar(contexto, 3)

      for (const fuente of contexto.fuentes) {
        expect(fuente.inicio).not.toBeNull()
        expect(fuente.fin).not.toBeNull()
        expect(fuente.fin! - fuente.inicio!).toBeLessThan(5)
      }
    })
  })

  describe('envolventes', () => {
    const TEMAS: Tema[] = [
      { clave: 'titulo' },
      { clave: 'sala', calabozo: 1 },
      { clave: 'combate', calabozo: 3 },
      { clave: 'boss', calabozo: 6 },
      { clave: 'final' },
    ]

    it.each(TEMAS)('cada_nota_de_$clave_y_de_cada_efecto_entra_y_sale_con_rampa', (tema) => {
      const { contexto, motor } = preparar()
      const compilado = compilar(PARTITURAS[tema.clave], tema.calabozo)
      sonando(motor, contexto, tema)
      avanzar(contexto, compilado.pasosPorVuelta * compilado.segundosPorPaso + 1)
      for (const efecto of Object.keys(EFECTOS) as Efecto[]) {
        motor.tocarEfecto(efecto)
        avanzar(contexto, 2)
      }

      const notas = notasDe(contexto)
      expect(notas.length).toBeGreaterThan(50)
      for (const nota of notas) {
        const eventos = nota.ganancia.gain.eventos
        expect(nota.ganancia.gain.value).toBe(0)
        expect(saltosDe(nota.ganancia.gain, 0)).toEqual([])
        // Arranca en cero cuando arranca la fuente y sube con una rampa que tarda algo.
        expect(eventos[0]).toEqual({ tipo: 'fijar', valor: 0, tiempo: nota.inicio })
        expect(eventos[1].tipo).toBe('lineal')
        expect(eventos[1].valor).toBeGreaterThan(0)
        expect(eventos[1].tiempo).toBeGreaterThan(nota.inicio)
        // Termina en cero con una rampa que tarda algo, antes de que pare la fuente.
        const ultimo = eventos.at(-1)!
        const anteultimo = eventos.at(-2)!
        expect(ultimo.tipo).toBe('lineal')
        expect(ultimo.valor).toBe(0)
        expect(anteultimo.valor).toBeGreaterThan(0)
        expect(ultimo.tiempo).toBeGreaterThan(anteultimo.tiempo)
        expect(nota.fin).toBeGreaterThanOrEqual(ultimo.tiempo)
      }
      for (const ganancia of contexto.ganancias) expect(saltosDe(ganancia.gain, ganancia.gain.value)).toEqual([])
    })
  })

  describe('pestaña oculta', () => {
    it('se_suspende_al_ocultarse_y_al_volver_retoma_sin_amontonar_notas', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)

      motor.pausar(true)
      expect(contexto.llamadas).not.toContain('suspend')
      avanzar(contexto, 1)
      expect(contexto.llamadas.at(-1)).toBe('suspend')
      expect(contexto.suspensiones.at(-1)).toBeGreaterThanOrEqual(finDelApagado(contexto))
      const antes = contexto.fuentes.length
      contexto.avanzar(120)
      vi.advanceTimersByTime(10_000)
      motor.tocarEfecto('critico')
      expect(contexto.fuentes).toHaveLength(antes)

      motor.pausar(false)
      vi.advanceTimersByTime(PROGRAMACION.intervaloMs)

      expect(contexto.llamadas.at(-1)).toBe('resume')
      const nuevas = notasDesde(contexto, antes)
      expect(nuevas.length).toBeGreaterThan(0)
      expect(nuevas.length).toBeLessThanOrEqual(cotaDeNotasPendientes('sala', 1))
      for (const nota of nuevas) expect(nota.inicio).toBeGreaterThanOrEqual(contexto.currentTime)
    })

    it('si_vuelve_antes_de_suspender_no_suspende', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)

      motor.pausar(true)
      motor.pausar(false)
      vi.advanceTimersByTime(2000)

      expect(contexto.llamadas).not.toContain('suspend')
    })
  })

  describe('sin Web Audio', () => {
    it('sin_fabrica_no_esta_disponible_y_ninguna_llamada_falla', () => {
      const motor = crearMotor(null)

      expect(motor.disponible).toBe(false)
      expect(() => {
        motor.tocarTema(SALA_1)
        motor.iniciar()
        motor.silenciar(true)
        motor.silenciar(false)
        motor.pausar(true)
        motor.pausar(false)
        motor.tocarEfecto('error')
        motor.detener()
      }).not.toThrow()
    })

    it('si_la_fabrica_devuelve_null_al_primer_gesto_deja_de_estar_disponible_y_avisa', () => {
      const motor = crearMotor(() => null)
      const oyente = vi.fn()
      motor.suscribir(oyente)

      motor.iniciar()

      expect(motor.disponible).toBe(false)
      expect(oyente).toHaveBeenCalled()
    })

    it('si_crear_el_contexto_lanza_queda_sin_sonido_sin_propagar_el_error_ni_ensuciar_la_consola', () => {
      const consola = [vi.spyOn(console, 'error'), vi.spyOn(console, 'warn'), vi.spyOn(console, 'log')]
      const motor = crearMotor(() => {
        throw new DOMException('no permitido', 'NotAllowedError')
      })
      motor.tocarTema(SALA_1)

      expect(() => motor.iniciar()).not.toThrow()
      expect(motor.disponible).toBe(false)
      for (const espia of consola) expect(espia).not.toHaveBeenCalled()
    })

    it('si_algo_falla_al_programar_una_nota_se_descarta_y_el_motor_sigue_disponible_sin_propagar_el_error', () => {
      const contexto = new ContextoFalso()
      const crear = contexto.createOscillator.bind(contexto)
      let fallas = 1
      contexto.createOscillator = () => {
        if (fallas-- > 0) throw new Error('roto')
        return crear()
      }
      const motor = crearMotor(fabricaFalsa(contexto))
      const oyente = vi.fn()
      motor.suscribir(oyente)
      motor.tocarTema(SALA_1)

      expect(() => {
        motor.iniciar()
        avanzar(contexto, 1)
        motor.tocarEfecto('critico')
      }).not.toThrow()

      expect(motor.disponible).toBe(true)
      expect(oyente).not.toHaveBeenCalled()
      expect(contexto.llamadas).not.toContain('close')
      expect(notasDe(contexto).length).toBeGreaterThan(1)
    })

    it('si_una_nota_falla_a_medio_armar_sus_nodos_quedan_desconectados', () => {
      const contexto = new ContextoFalso()
      contexto.createOscillator = () => {
        throw new Error('roto')
      }
      const motor = crearMotor(fabricaFalsa(contexto))
      motor.tocarTema(SALA_1)

      motor.iniciar()
      avanzar(contexto, 1)

      expect(motor.disponible).toBe(true)
      const deNota = contexto.ganancias.filter((ganancia) => ganancia.gain.eventos.length > 0 && ganancia.salidas.length > 0)
      expect(deNota.length).toBeGreaterThan(0)
      expect(deNota.filter((ganancia) => ganancia.gain.value === 0).every((ganancia) => ganancia.desconectado)).toBe(true)
    })

    it('si_falla_una_nota_de_un_efecto_el_resto_del_efecto_suena_y_el_motor_sigue', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)
      const antes = contexto.fuentes.length
      const crear = contexto.createOscillator.bind(contexto)
      let fallas = 1
      contexto.createOscillator = () => {
        if (fallas-- > 0) throw new Error('roto')
        return crear()
      }

      expect(() => motor.tocarEfecto('critico')).not.toThrow()

      expect(motor.disponible).toBe(true)
      expect(contexto.fuentes.length - antes).toBe(EFECTOS.critico.length - 1)
      expect(contexto.llamadas).not.toContain('close')
    })

    it('sin_detune_en_el_oscilador_las_notas_suenan_sin_vibrato_y_sin_lanzar', () => {
      const contexto = new ContextoFalso()
      const crear = contexto.createOscillator.bind(contexto)
      contexto.createOscillator = () => {
        const oscilador = crear()
        Reflect.deleteProperty(oscilador, 'detune')
        return oscilador
      }
      const motor = crearMotor(fabricaFalsa(contexto))
      motor.tocarTema({ clave: 'titulo' })

      expect(() => {
        motor.iniciar()
        avanzar(contexto, 6)
      }).not.toThrow()

      expect(motor.disponible).toBe(true)
      expect(contexto.fuentes.length).toBeGreaterThan(0)
      // Sin vibrato no hay LFO: toda fuente es una nota.
      expect(notasDe(contexto)).toHaveLength(contexto.fuentes.length)
    })

    it('la_fabrica_del_navegador_es_null_sin_AudioContext_y_usa_el_prefijado_si_es_lo_unico_que_hay', () => {
      vi.stubGlobal('AudioContext', undefined)
      expect(fabricaDelNavegador()).toBeNull()

      const contexto = new ContextoFalso()
      vi.stubGlobal(
        'webkitAudioContext',
        vi.fn(function () {
          return contexto
        }),
      )
      expect(fabricaDelNavegador()?.()).toBe(contexto)
    })
  })

  describe('limpieza de nodos', () => {
    /** Las ganancias de las voces: la envolvente de cada nota y la profundidad del vibrato. */
    function gananciasDeVoces(contexto: ContextoFalso): GananciaFalsa[] {
      const envolventes = notasDe(contexto).map((nota) => nota.ganancia)
      const profundidades = contexto.ganancias.filter((ganancia) => ganancia.salidas.some((salida) => salida instanceof ParamFalso))
      return [...envolventes, ...profundidades]
    }

    it('al_terminar_cada_fuente_se_desconectan_todos_los_nodos_de_su_voz_osciladores_lfo_ganancias_y_ruido', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto, { clave: 'combate', calabozo: 1 })
      avanzar(contexto, 4)
      const voces = gananciasDeVoces(contexto)
      const lfos = contexto.fuentes.filter((fuente) => !notasDe(contexto).some((nota) => nota.fuente === fuente))
      expect(lfos.length).toBeGreaterThan(0)
      expect(contexto.fuentes.some((fuente) => fuente instanceof FuenteDeBufferFalsa)).toBe(true)
      expect(contexto.filtros.length).toBeGreaterThan(0)
      for (const nodo of [...contexto.fuentes, ...contexto.filtros, ...voces]) expect(nodo.desconectado).toBe(false)

      for (const fuente of contexto.fuentes) fuente.terminar()

      for (const nodo of [...contexto.fuentes, ...contexto.filtros, ...voces]) expect(nodo.desconectado).toBe(true)
      // Los buses y la mezcla siguen conectados: la música continúa.
      expect(maestroDe(contexto)!.desconectado).toBe(false)
    })

    it('una_voz_no_se_desconecta_mientras_su_fuente_sigue_sonando', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)
      const [primera, segunda] = notasDe(contexto)

      primera.fuente.terminar()

      expect(primera.ganancia.desconectado).toBe(true)
      expect(segunda.ganancia.desconectado).toBe(false)
    })

    it('los_efectos_tambien_desconectan_sus_nodos_al_terminar', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)
      const antes = contexto.fuentes.length

      motor.tocarEfecto('critico')
      const nuevas = notasDe(contexto).filter((nota) => contexto.fuentes.indexOf(nota.fuente) >= antes)
      expect(nuevas).toHaveLength(EFECTOS.critico.length)
      for (const nota of nuevas) nota.fuente.terminar()

      for (const nota of nuevas) {
        expect(nota.fuente.desconectado).toBe(true)
        expect(nota.ganancia.desconectado).toBe(true)
      }
    })

    it('detener_desconecta_lo_que_se_estaba_desvaneciendo_y_no_guarda_nada', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)
      const busDeLaSala = notasDe(contexto).at(-1)!.bus
      motor.tocarTema({ clave: 'combate', calabozo: 1 })
      expect(busDeLaSala.desconectado).toBe(false)

      motor.detener()

      expect(busDeLaSala.desconectado).toBe(true)
    })

    it('lo_desvanecido_se_desconecta_cuando_pasa_el_tiempo_aunque_el_sonido_ya_se_haya_apagado', () => {
      const { contexto, motor } = preparar()
      sonando(motor, contexto)
      motor.silenciar(true)

      avanzar(contexto, 10)
      motor.silenciar(false)
      avanzar(contexto, 1)

      expect(maestroDe(contexto)!.desconectado).toBe(false)
      const retirada = contexto.ganancias.find((ganancia) => ganancia.salidas.includes(maestroDe(contexto)!) && ganancia.desconectado)
      expect(retirada).toBeDefined()
    })
  })

  it('detener_cierra_el_contexto_y_no_programa_mas', () => {
    const { contexto, motor } = preparar()
    sonando(motor, contexto)
    const antes = contexto.fuentes.length

    motor.detener()
    avanzar(contexto, 5)
    motor.tocarEfecto('critico')

    expect(contexto.llamadas).toContain('close')
    expect(contexto.fuentes).toHaveLength(antes)
  })

  it('la_musica_queda_bien_por_debajo_de_los_efectos_y_juntos_no_saturan', () => {
    const picoDeMusica = Math.max(
      ...Object.values(PARTITURAS).map((p) => p.voces.reduce((suma, voz) => suma + voz.volumen, 0)),
    ) * MEZCLA.musica * MEZCLA.maestro
    const picoDeEfecto = (efecto: Efecto) => {
      const notas = EFECTOS[efecto]
      // El peor caso: todas las notas que se pisan en algún instante, sumadas.
      return Math.max(
        ...notas.map((nota) =>
          notas
            .filter((otra) => otra.inicio <= nota.inicio && otra.inicio + otra.duracion > nota.inicio)
            .reduce((suma, otra) => suma + otra.volumen, 0),
        ),
      ) * MEZCLA.efectos * MEZCLA.maestro
    }
    const picoDeEfectos = Math.max(...(Object.keys(EFECTOS) as Efecto[]).map(picoDeEfecto))
    const melodia = Math.max(...Object.values(PARTITURAS).map((p) => p.voces.find((v) => v.papel === 'melodia')!.volumen))
    const efectoMasSuave = Math.min(...Object.values(EFECTOS).map((notas) => Math.max(...notas.map((n) => n.volumen))))

    expect(picoDeMusica + picoDeEfectos).toBeLessThan(0.9)
    expect((efectoMasSuave * MEZCLA.efectos) / (melodia * MEZCLA.musica)).toBeGreaterThanOrEqual(2)
    expect(MEZCLA.maestro).toBeLessThanOrEqual(0.7)
  })
})
