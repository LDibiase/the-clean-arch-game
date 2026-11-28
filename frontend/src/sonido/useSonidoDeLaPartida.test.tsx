import { render, renderHook, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import type { ReactNode } from 'react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from '../App'
import type { Efectividad, VistaPartida } from '../api/tipos'
import { olvidarJugador } from '../estado/jugadorId'
import { fabricaFalsa, notasDe, OsciladorFalso } from '../test/audioFalso'
import { respuestaError, respuestaJson, simularFetch } from '../test/ayudas'
import {
  enemigosDelCalabozo1,
  fabricaCalabozo,
  fabricaCombate,
  fabricaHechizos,
  fabricaPartida,
  fabricaRonda,
  partidaContraElMonolito,
  partidaEnCombate,
  partidaTerminada,
} from '../test/fabricas'
import { montarApp } from '../test/montarApp'
import { motorEspia } from '../test/motorEspia'
import { crearMotor } from './motor'
import { compilar, frecuenciaDe } from './notacion'
import { PARTITURAS } from './partituras'
import { olvidarPreferenciaDeSonido } from './preferencia'
import { SonidoProvider } from './SonidoContexto'
import type { Efecto, Tema } from './tipos'
import { useSonidoDeLaPartida } from './useSonidoDeLaPartida'

// El tema y los efectos se piden en efectos de React, que pueden correr un instante después de que la pantalla
// aparece cuando la respuesta del servidor llegó fuera de act: por eso cada comprobación espera con waitFor, y la
// de que algo no sonó espera antes una señal positiva del mismo dibujo (el tema pedido).

const PRIMER_HECHIZO = fabricaHechizos()[0].nombre

describe('el sonido sigue a la partida', () => {
  let fetchMock: ReturnType<typeof simularFetch>
  let motor: ReturnType<typeof motorEspia>

  beforeEach(() => {
    fetchMock = simularFetch()
    motor = motorEspia()
    olvidarPreferenciaDeSonido()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  const temasPedidos = (temas: Tema[]) => waitFor(() => expect(motor.temas).toEqual(temas))
  const efectosSonados = (efectos: Efecto[]) => waitFor(() => expect(motor.efectos).toEqual(efectos))

  async function enPantalla(partida: VistaPartida, titulo: RegExp | string) {
    const usuario = userEvent.setup()
    const vista = montarApp(fetchMock, partida, { motor })
    await screen.findByRole('heading', { level: 1, name: titulo })
    return { usuario, ...vista }
  }

  async function lanzar(usuario: ReturnType<typeof userEvent.setup>, efectividad: Efectividad, partida: VistaPartida) {
    fetchMock.mockResolvedValueOnce(
      respuestaJson(200, fabricaRonda({ efectividad, danio: efectividad === 'ERROR' ? 0 : 1, codigoArreglado: null, partida })),
    )
    await usuario.click(screen.getByRole('button', { name: PRIMER_HECHIZO }))
    await screen.findByRole('button', { name: 'Continuar' })
  }

  describe('temas', () => {
    it('el_titulo_suena_con_el_tema_del_titulo', async () => {
      olvidarJugador()
      fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'Jugador no registrado'))
      render(
        <SonidoProvider motor={motor}>
          <App />
        </SonidoProvider>,
      )

      await screen.findByLabelText('Tu apodo')

      await temasPedidos([{ clave: 'titulo' }])
    })

    it('la_sala_suena_con_su_tema_y_el_numero_de_su_calabozo', async () => {
      await enPantalla(fabricaPartida({ calabozo: fabricaCalabozo({ numero: 3 }) }), 'La Cripta del Controller')

      await temasPedidos([{ clave: 'sala', calabozo: 3 }])
    })

    it('un_combate_contra_un_enemigo_menor_suena_con_el_tema_de_combate', async () => {
      await enPantalla(partidaEnCombate(), 'Slime de SQL')

      await temasPedidos([{ clave: 'combate', calabozo: 1 }])
    })

    it('un_combate_contra_el_jefe_del_calabozo_suena_con_el_tema_del_boss', async () => {
      await enPantalla(partidaEnCombate({ enemigoId: 'c1-controller-obeso' }), 'Controller Obeso')

      await temasPedidos([{ clave: 'boss', calabozo: 1 }])
    })

    it('un_combate_contra_el_jefe_final_suena_con_el_tema_del_boss', async () => {
      await enPantalla(partidaContraElMonolito(fabricaCombate({ enemigoId: 'c6-monolito' })), 'El Monolito')

      await temasPedidos([{ clave: 'boss', calabozo: 6 }])
    })

    it('la_eleccion_de_camino_mantiene_el_tema_del_boss', async () => {
      await enPantalla(partidaContraElMonolito(), /El Monolito: elegí el camino/)

      await temasPedidos([{ clave: 'boss', calabozo: 6 }])
    })

    it('el_final_suena_con_el_tema_del_final', async () => {
      await enPantalla(partidaTerminada(), /Lo lograste/)

      await temasPedidos([{ clave: 'final' }])
    })

    it('enfrentar_cambia_al_combate_y_volver_de_una_victoria_vuelve_a_la_sala', async () => {
      const { usuario } = await enPantalla(fabricaPartida(), 'La Cripta del Controller')
      fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate()))

      await usuario.click(screen.getByRole('button', { name: 'Enfrentar' }))
      await screen.findByRole('heading', { level: 1, name: 'Slime de SQL' })
      await lanzar(usuario, 'CRITICO', partidaEnCombate({ estado: 'GANADO', vidaEnemigo: 0, situacion: null }))
      await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
      await usuario.click(screen.getByRole('button', { name: 'Volver a la sala' }))

      await temasPedidos([
        { clave: 'sala', calabozo: 1 },
        { clave: 'combate', calabozo: 1 },
        { clave: 'sala', calabozo: 1 },
      ])
    })

    it('al_bajar_de_calabozo_el_tema_de_la_sala_baja_con_el', async () => {
      const { usuario } = await enPantalla(fabricaPartida({ puedeBajar: true }), 'La Cripta del Controller')
      fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaPartida({ calabozo: fabricaCalabozo({ numero: 2, nombre: 'El Osario' }) })))

      await usuario.click(screen.getByRole('button', { name: 'Bajar al siguiente calabozo' }))
      await screen.findByRole('heading', { level: 1, name: 'El Osario' })

      await temasPedidos([
        { clave: 'sala', calabozo: 1 },
        { clave: 'sala', calabozo: 2 },
      ])
    })

    it('mientras_carga_o_sin_conexion_no_pide_ningun_tema_y_al_volver_pide_el_de_la_pantalla', async () => {
      olvidarJugador()
      fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))
      fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaPartida()))
      const usuario = userEvent.setup()
      render(
        <SonidoProvider motor={motor}>
          <App />
        </SonidoProvider>,
      )

      await usuario.click(await screen.findByRole('button', { name: 'Reintentar' }))
      await screen.findByRole('heading', { level: 1, name: 'La Cripta del Controller' })

      // Sin conexión no hay partida: sin esta regla, la pantalla de error habría pedido el tema del título.
      await temasPedidos([{ clave: 'sala', calabozo: 1 }])
    })
  })

  describe('efectos', () => {
    it.each<[Efectividad, Efecto]>([
      ['CRITICO', 'critico'],
      ['PARCIAL', 'parcial'],
      ['ERROR', 'error'],
    ])('un_resultado_%s_suena_%s_una_sola_vez_aunque_se_vuelva_a_dibujar', async (efectividad, efecto) => {
      const { usuario, rerender } = await enPantalla(partidaEnCombate(), 'Slime de SQL')

      await lanzar(usuario, efectividad, partidaEnCombate({ corazones: 4, vidaEnemigo: 3 }))
      await efectosSonados([efecto])
      rerender(<App />)
      await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
      await screen.findByRole('button', { name: PRIMER_HECHIZO })
      rerender(<App />)

      await efectosSonados([efecto])
    })

    it('dos_resultados_iguales_seguidos_suenan_dos_veces', async () => {
      const { usuario } = await enPantalla(partidaEnCombate(), 'Slime de SQL')

      await lanzar(usuario, 'CRITICO', partidaEnCombate({ vidaEnemigo: 3 }))
      await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
      await lanzar(usuario, 'CRITICO', partidaEnCombate({ vidaEnemigo: 2 }))

      await efectosSonados(['critico', 'critico'])
    })

    it('vencer_a_un_enemigo_menor_suena_vencido_al_ver_su_fin_una_sola_vez', async () => {
      const { usuario, rerender } = await enPantalla(partidaEnCombate(), 'Slime de SQL')

      await lanzar(usuario, 'CRITICO', partidaEnCombate({ estado: 'GANADO', vidaEnemigo: 0, situacion: null }))
      await efectosSonados(['critico'])
      await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
      await screen.findByRole('heading', { name: '¡Enemigo derrotado!' })
      await efectosSonados(['critico', 'vencido'])
      rerender(<App />)

      await efectosSonados(['critico', 'vencido'])
    })

    it('vencer_al_jefe_del_calabozo_suena_calabozoSuperado', async () => {
      const bossVencido = fabricaPartida({
        calabozo: fabricaCalabozo({ enemigos: enemigosDelCalabozo1().map((e) => ({ ...e, vencido: true, disponible: false })) }),
        combate: fabricaCombate({ enemigoId: 'c1-controller-obeso', vidaEnemigo: 0, estado: 'GANADO', situacion: null }),
        puedeBajar: true,
      })
      const { usuario } = await enPantalla(partidaEnCombate({ enemigoId: 'c1-controller-obeso' }), 'Controller Obeso')

      await lanzar(usuario, 'PARCIAL', bossVencido)
      await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
      await screen.findByRole('heading', { name: '¡Calabozo superado!' })

      await efectosSonados(['parcial', 'calabozoSuperado'])
    })

    it('vencer_al_jefe_final_tambien_suena_calabozoSuperado', async () => {
      const ganado = partidaContraElMonolito(
        fabricaCombate({ enemigoId: 'c6-monolito', vidaEnemigo: 0, estado: 'GANADO', situacion: null }),
        { terminada: true, caminoElegido: 'ESTRANGULAR' },
      )
      const { usuario } = await enPantalla(partidaContraElMonolito(fabricaCombate({ enemigoId: 'c6-monolito' })), 'El Monolito')

      await lanzar(usuario, 'CRITICO', ganado)
      await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
      await screen.findByRole('button', { name: 'Ver el final' })

      await efectosSonados(['critico', 'calabozoSuperado'])
    })

    it('perder_suena_derrota_al_ver_su_fin', async () => {
      const { usuario } = await enPantalla(partidaEnCombate({ corazones: 1 }), 'Slime de SQL')

      await lanzar(usuario, 'ERROR', partidaEnCombate({ estado: 'PERDIDO', corazones: 0, situacion: null }))
      await efectosSonados(['error'])
      await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
      await screen.findByRole('heading', { name: 'Te quedaste sin corazones' })

      await efectosSonados(['error', 'derrota'])
    })

    it('el_resultado_que_lleva_a_elegir_camino_no_suena_como_fin', async () => {
      const { usuario } = await enPantalla(partidaContraElMonolito(fabricaCombate({ enemigoId: 'c6-monolito' })), 'El Monolito')

      await lanzar(usuario, 'CRITICO', partidaContraElMonolito())
      await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
      await screen.findByRole('heading', { level: 1, name: /elegí el camino/ })

      await efectosSonados(['critico'])
    })

    it('un_lanzamiento_rechazado_no_suena', async () => {
      const { usuario } = await enPantalla(partidaEnCombate(), 'Slime de SQL')
      await temasPedidos([{ clave: 'combate', calabozo: 1 }])
      fetchMock.mockResolvedValueOnce(respuestaError(409, 'conflicto', 'La partida cambió'))
      fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate({ ronda: 1 })))

      await usuario.click(screen.getByRole('button', { name: PRIMER_HECHIZO }))
      await screen.findByRole('alert')
      await waitFor(() => expect(screen.getByRole('button', { name: PRIMER_HECHIZO })).toBeEnabled())

      expect(motor.efectos).toEqual([])
    })

    it('la_revancha_tras_una_derrota_retoma_el_combate_y_cada_efecto_suena_una_sola_vez', async () => {
      const { usuario } = await enPantalla(partidaEnCombate({ corazones: 1 }), 'Slime de SQL')

      await lanzar(usuario, 'ERROR', partidaEnCombate({ estado: 'PERDIDO', corazones: 0, situacion: null }))
      await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
      await screen.findByRole('heading', { name: 'Te quedaste sin corazones' })
      await efectosSonados(['error', 'derrota'])
      fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate()))
      await usuario.click(screen.getByRole('button', { name: 'Reintentar' }))
      await screen.findByRole('button', { name: PRIMER_HECHIZO })
      await lanzar(usuario, 'CRITICO', partidaEnCombate({ vidaEnemigo: 3 }))

      await efectosSonados(['error', 'derrota', 'critico'])
      // Sigue sonando el tema de combate: no se pidió otro entre medio ni se repitió.
      expect(motor.temas).toEqual([{ clave: 'combate', calabozo: 1 }])
    })

    it('un_409_seguido_de_la_recarga_de_la_partida_no_dispara_efectos_viejos_ni_repetidos', async () => {
      const { usuario } = await enPantalla(partidaEnCombate(), 'Slime de SQL')
      await lanzar(usuario, 'CRITICO', partidaEnCombate({ vidaEnemigo: 3 }))
      await efectosSonados(['critico'])
      await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
      await screen.findByRole('button', { name: PRIMER_HECHIZO })
      // Otra pestaña ya terminó el combate: el servidor rechaza con 409 y la recarga trae el combate perdido.
      fetchMock.mockResolvedValueOnce(respuestaError(409, 'conflicto', 'La partida cambió'))
      fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaEnCombate({ estado: 'PERDIDO', corazones: 0, situacion: null, ronda: 2 })))

      await usuario.click(screen.getByRole('button', { name: PRIMER_HECHIZO }))
      await screen.findByRole('heading', { name: 'Te quedaste sin corazones' })

      expect(motor.efectos).toEqual(['critico'])
    })

    it.each<[string, VistaPartida, string | RegExp, Tema]>([
      [
        'una victoria',
        partidaEnCombate({ estado: 'GANADO', vidaEnemigo: 0, situacion: null }),
        '¡Enemigo derrotado!',
        { clave: 'combate', calabozo: 1 },
      ],
      [
        'un calabozo superado',
        fabricaPartida({
          combate: fabricaCombate({ enemigoId: 'c1-controller-obeso', vidaEnemigo: 0, estado: 'GANADO', situacion: null }),
        }),
        '¡Calabozo superado!',
        { clave: 'boss', calabozo: 1 },
      ],
      [
        'una derrota',
        partidaEnCombate({ estado: 'PERDIDO', corazones: 0, situacion: null }),
        'Te quedaste sin corazones',
        { clave: 'combate', calabozo: 1 },
      ],
      ['el final', partidaTerminada(), /Lo lograste/, { clave: 'final' }],
    ])('recargar_la_pagina_en_%s_no_suena_nada', async (_, partida, titulo, tema) => {
      montarApp(fetchMock, partida, { motor })

      await screen.findByRole('heading', { name: titulo })
      await temasPedidos([tema])

      expect(motor.efectos).toEqual([])
    })
  })

  describe('sin Web Audio el juego se juega igual', () => {
    it.each([
      ['sin AudioContext', () => crearMotor(null)],
      ['si el navegador no deja crear el contexto', () => crearMotor(() => null)],
      [
        'si crear el contexto lanza',
        () =>
          crearMotor(() => {
            throw new DOMException('no permitido', 'NotAllowedError')
          }),
      ],
    ])('%s: se gana un combate de punta a punta, sin botón de sonido y sin errores', async (_, crear) => {
      const consola = [vi.spyOn(console, 'error'), vi.spyOn(console, 'warn')]
      const usuario = userEvent.setup()
      montarApp(fetchMock, partidaEnCombate(), { motor: crear() })
      await screen.findByRole('heading', { level: 1, name: 'Slime de SQL' })
      const ganado = partidaEnCombate({ vidaEnemigo: 0, estado: 'GANADO', situacion: null })
      fetchMock.mockResolvedValueOnce(respuestaJson(200, fabricaRonda({ partida: ganado })))

      await usuario.click(screen.getByRole('button', { name: PRIMER_HECHIZO }))

      expect(await screen.findByRole('heading', { name: '¡Golpe crítico!' })).toBeInTheDocument()
      expect(screen.getByText('vida 0 de 4')).toBeInTheDocument()
      await usuario.click(screen.getByRole('button', { name: 'Continuar' }))
      await waitFor(() => expect(screen.getByRole('heading', { name: '¡Enemigo derrotado!' })).toHaveFocus())
      await usuario.click(screen.getByRole('button', { name: 'Volver a la sala' }))
      expect(screen.getByRole('heading', { level: 1, name: 'La Cripta del Controller' })).toBeInTheDocument()
      expect(screen.queryByRole('button', { name: /sonido/ })).not.toBeInTheDocument()
      for (const espia of consola) expect(espia).not.toHaveBeenCalled()
    })
  })

  it('el_mismo_resultado_no_vuelve_a_sonar_aunque_cambie_la_partida_mientras_se_ve', () => {
    const ronda = fabricaRonda({ efectividad: 'PARCIAL' })
    const { rerender } = renderHook(({ partida }) => useSonidoDeLaPartida(undefined, ronda, partida), {
      initialProps: { partida: ronda.partida },
      wrapper: ({ children }: { children: ReactNode }) => <SonidoProvider motor={motor}>{children}</SonidoProvider>,
    })

    rerender({ partida: { ...ronda.partida } })
    rerender({ partida: { ...ronda.partida, puedeBajar: true } })

    expect(motor.efectos).toEqual(['parcial'])
  })

  describe('con el motor de verdad', () => {
    it('no_hay_contexto_antes_del_primer_gesto_y_el_primero_arranca_el_tema_de_la_pantalla', async () => {
      const fabrica = fabricaFalsa()
      const usuario = userEvent.setup()
      montarApp(fetchMock, fabricaPartida({ calabozo: fabricaCalabozo({ numero: 4 }) }), { motor: crearMotor(fabrica) })
      await screen.findByRole('heading', { level: 1, name: 'La Cripta del Controller' })
      expect(fabrica.llamadas).toBe(0)

      await usuario.keyboard('a')

      expect(fabrica.llamadas).toBe(1)
      await waitFor(() => expect(notasDe(fabrica.contexto).length).toBeGreaterThan(0))
      const notas = notasDe(fabrica.contexto)
      const primeras = notas
        .filter((nota) => nota.inicio === notas[0].inicio && nota.fuente instanceof OsciladorFalso)
        .map((nota) => nota.frecuencia!)
        .sort((a, b) => a - b)
      const esperadas = compilar(PARTITURAS.sala, 4)
        .porPaso[0].filter((evento) => evento.midi !== null)
        .map((evento) => frecuenciaDe(evento.midi!))
        .sort((a, b) => a - b)
      expect(primeras).toEqual(esperadas.map((f) => expect.closeTo(f, 6)))
      expect(screen.getByRole('button', { name: 'Sonido', pressed: true })).toBeInTheDocument()
    })
  })
})
