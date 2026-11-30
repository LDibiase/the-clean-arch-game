import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { VistaRonda } from '../api/tipos'
import { partidaDeEjemplo, respuestaError, respuestaJson, simularFetch } from '../test/ayudas'
import { olvidarJugador } from './jugadorId'
import { ErrorDeApi } from '../api/cliente'
import { mensajeParaElJugador, usePartida } from './usePartida'

describe('usePartida', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    olvidarJugador()
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  function metodosYRutas() {
    return fetchMock.mock.calls.map(([url, init]) => `${init?.method} ${new URL(String(url)).pathname}`)
  }

  it('carga la partida al montar', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))

    const { result } = renderHook(() => usePartida())

    expect(result.current.cargando).toBe(true)
    expect(result.current.listo).toBe(false)
    await waitFor(() => expect(result.current.listo).toBe(true))
    expect(result.current.partida?.apodo).toBe('Ana')
    expect(result.current.cargando).toBe(false)
    expect(result.current.error).toBeNull()
  })

  it('un 404 al cargar deja partida en null y sin error', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No existe el jugador'))

    const { result } = renderHook(() => usePartida())

    await waitFor(() => expect(result.current.listo).toBe(true))
    expect(result.current.partida).toBeNull()
    expect(result.current.error).toBeNull()
  })

  it('un 404 sin el cuerpo de error del servidor al cargar es un error, no un jugador sin partida', async () => {
    fetchMock.mockResolvedValueOnce(new Response('<html>Not Found</html>', { status: 404 }))

    const { result } = renderHook(() => usePartida())

    await waitFor(() => expect(result.current.listo).toBe(true))
    expect(result.current.error).toMatchObject({ status: 404, codigo: 'respuesta_invalida' })
    expect(result.current.partida).toBeNull()
  })

  it('un fallo de red al cargar expone el error y reintentar vuelve a pedir la partida', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.error?.status).toBe(0))

    await act(() => result.current.acciones.reintentar())

    expect(result.current.error).toBeNull()
    expect(result.current.partida?.apodo).toBe('Ana')
    expect(metodosYRutas()).toEqual(['GET /api/partida', 'GET /api/partida'])
  })

  it('ignora una accion mientras hay un pedido en vuelo', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No existe'))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    let terminar!: (r: Response) => void
    fetchMock.mockReturnValueOnce(new Promise<Response>((resolver) => (terminar = resolver)))

    let primera!: Promise<boolean>
    await act(async () => {
      primera = result.current.acciones.registrar('Ana')
      void result.current.acciones.registrar('Ana')
      void result.current.acciones.registrar('Ana')
    })

    expect(result.current.cargando).toBe(true)
    expect(metodosYRutas()).toEqual(['GET /api/partida', 'POST /api/jugadores'])
    await act(async () => {
      terminar(respuestaJson(200, partidaDeEjemplo('Ana')))
      await primera
    })
    expect(result.current.cargando).toBe(false)
    expect(result.current.partida?.apodo).toBe('Ana')
  })

  it('un 409 en una accion conserva la partida, expone el mensaje y la recarga del servidor', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    const alAgregarCombate = { ...partidaDeEjemplo('Ana'), puedeBajar: true }
    fetchMock.mockResolvedValueOnce(respuestaError(409, 'conflicto', 'La partida cambió, probá de nuevo'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, alAgregarCombate))

    await act(() => result.current.acciones.bajar())

    expect(result.current.error).toMatchObject({ status: 409, mensaje: 'La partida cambió, probá de nuevo' })
    expect(result.current.partida).toEqual(alAgregarCombate)
    expect(metodosYRutas()).toEqual(['GET /api/partida', 'POST /api/partida/bajar', 'GET /api/partida'])
  })

  it('lanzarHechizo guarda ultimaRonda y la partida que vino con ella hasta cerrarRonda', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    const ronda: VistaRonda = {
      efectividad: 'CRITICO',
      explicacion: 'Bien hecho',
      codigoArreglado: 'codigo',
      danio: 2,
      otrasOpciones: [],
      partida: { ...partidaDeEjemplo('Ana'), puedeBajar: true },
    }
    fetchMock.mockResolvedValueOnce(respuestaJson(200, ronda))

    await act(() => result.current.acciones.lanzarHechizo(0, 'b'))

    expect(result.current.ultimaRonda).toEqual(ronda)
    expect(result.current.partida).toEqual(ronda.partida)

    act(() => result.current.acciones.cerrarRonda())

    expect(result.current.ultimaRonda).toBeNull()
    expect(result.current.partida).toEqual(ronda.partida)
  })
  it('lanzarHechizo llama a alEnviar solo si el pedido sale, no si hay otro en vuelo', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    let terminar!: (r: Response) => void
    fetchMock.mockReturnValueOnce(new Promise<Response>((resolver) => (terminar = resolver)))
    const primero = vi.fn()
    const segundo = vi.fn()

    let primera!: Promise<void>
    await act(async () => {
      primera = result.current.acciones.lanzarHechizo(0, 'a', primero)
      void result.current.acciones.lanzarHechizo(0, 'b', segundo)
    })

    expect(primero).toHaveBeenCalledTimes(1)
    expect(segundo).not.toHaveBeenCalled()
    expect(metodosYRutas()).toEqual(['GET /api/partida', 'POST /api/combates/actual/hechizos'])
    await act(async () => {
      terminar(respuestaError(409, 'conflicto', 'x'))
      fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
      await primera
    })
  })

  it('un 404 no_encontrado en una accion se trata como un 409: conserva el error y recarga la partida', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    const alRecargar = { ...partidaDeEjemplo('Ana'), puedeBajar: true }
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No hay combate abierto'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, alRecargar))

    await act(() => result.current.acciones.bajar())

    expect(result.current.error).toMatchObject({ status: 404, mensaje: 'No hay combate abierto' })
    expect(result.current.partida).toEqual(alRecargar)
    expect(metodosYRutas()).toEqual(['GET /api/partida', 'POST /api/partida/bajar', 'GET /api/partida'])
  })

  it('iniciarCombate informa si el servidor lo acepto', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    fetchMock.mockResolvedValueOnce(respuestaError(409, 'conflicto', 'x'))
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))

    let aceptado = false
    await act(async () => {
      aceptado = await result.current.acciones.iniciarCombate('c1-slime-sql')
    })
    expect(aceptado).toBe(true)
    await act(async () => {
      aceptado = await result.current.acciones.iniciarCombate('c1-slime-sql')
    })
    expect(aceptado).toBe(false)
  })
  it('un 404 no_encontrado en una accion seguido de una recarga que tambien da 404 deja sin partida y sin error', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No existe'))
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No existe'))

    await act(() => result.current.acciones.bajar())

    expect(result.current.partida).toBeNull()
    expect(result.current.partidaAlCargar).toBeNull()
    expect(result.current.error).toBeNull()
  })

  it('si la partida ya no existe tras un 404 en una accion tambien se olvida la ultima ronda', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    const ronda: VistaRonda = {
      efectividad: 'CRITICO',
      explicacion: 'x',
      codigoArreglado: null,
      danio: 2,
      otrasOpciones: [],
      partida: partidaDeEjemplo('Ana'),
    }
    fetchMock.mockResolvedValueOnce(respuestaJson(200, ronda))
    await act(() => result.current.acciones.lanzarHechizo(0, 'a'))
    expect(result.current.ultimaRonda).toEqual(ronda)
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No existe'))
    fetchMock.mockResolvedValueOnce(respuestaError(404, 'no_encontrado', 'No existe'))

    await act(() => result.current.acciones.bajar())

    expect(result.current.partida).toBeNull()
    expect(result.current.ultimaRonda).toBeNull()
  })

  it('partidaAlCargar es la de la carga exitosa y no cambia con las acciones', async () => {
    fetchMock.mockResolvedValueOnce(new Response('x', { status: 500 }))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    expect(result.current.partidaAlCargar).toBeNull()
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    await act(() => result.current.acciones.reintentar())
    fetchMock.mockResolvedValueOnce(respuestaJson(200, { ...partidaDeEjemplo('Ana'), puedeBajar: true }))

    await act(() => result.current.acciones.bajar())

    expect(result.current.partidaAlCargar).toEqual(partidaDeEjemplo('Ana'))
    expect(result.current.partida?.puedeBajar).toBe(true)
  })
})

describe('mensajeParaElJugador', () => {
  it('si la partida cambió en el servidor muestra un texto propio y no el del servidor', () => {
    for (const error of [
      new ErrorDeApi(409, 'regla_violada', 'La situación c1-slime-sql-2 no tiene ese hechizo'),
      new ErrorDeApi(409, 'conflicto', 'La partida cambió mientras la modificabas.'),
      new ErrorDeApi(404, 'no_encontrado', 'No existe el jugador 3f2b8c1e-5a4d-4e6f-9b7a-1c2d3e4f5a6b'),
    ]) {
      expect(mensajeParaElJugador(error)).toBe('La partida cambió; te la mostramos como está ahora.')
    }
  })

  it('el rechazo del apodo se muestra con el mensaje del servidor', () => {
    const error = new ErrorDeApi(400, 'datos_invalidos', 'El apodo debe tener entre 1 y 20 caracteres')

    expect(mensajeParaElJugador(error)).toBe('El apodo debe tener entre 1 y 20 caracteres')
  })
})
