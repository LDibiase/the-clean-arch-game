import { act, renderHook, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { VistaRonda } from '../api/tipos'
import { conSesion, partidaDeEjemplo, respuestaError, respuestaJson, simularFetch, TOKEN_DE_PRUEBA } from '../test/ayudas'
import { guardarToken, leerToken, olvidarSesion } from './sesion'
import { ErrorDeApi } from '../api/cliente'
import { mensajeParaElJugador, usePartida } from './usePartida'

describe('usePartida', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    conSesion()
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

  it('sin token no pide nada: queda listo, sin partida y sin error', async () => {
    olvidarSesion()

    const { result } = renderHook(() => usePartida())

    expect(result.current.listo).toBe(true)
    expect(result.current.cargando).toBe(false)
    await waitFor(() => expect(result.current.listo).toBe(true))
    expect(result.current.partida).toBeNull()
    expect(result.current.rol).toBeNull()
    expect(result.current.error).toBeNull()
    expect(fetchMock).not.toHaveBeenCalled()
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
    olvidarSesion()
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    let terminar!: (r: Response) => void
    fetchMock.mockReturnValueOnce(new Promise<Response>((resolver) => (terminar = resolver)))

    let primera!: Promise<boolean>
    await act(async () => {
      primera = result.current.acciones.registrar('Ana', 'secreta123')
      void result.current.acciones.registrar('Ana', 'secreta123')
      void result.current.acciones.registrar('Ana', 'secreta123')
    })

    expect(result.current.cargando).toBe(true)
    expect(metodosYRutas()).toEqual(['POST /api/jugadores'])
    await act(async () => {
      terminar(respuestaJson(200, { token: 'tok-ana', rol: 'JUGADOR', partida: partidaDeEjemplo('Ana') }))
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

describe('usePartida con cuentas', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    olvidarSesion()
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  function metodosYRutas() {
    return fetchMock.mock.calls.map(([url, init]) => `${init?.method} ${new URL(String(url)).pathname}`)
  }

  async function conPartidaCargada() {
    conSesion()
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const hook = renderHook(() => usePartida())
    await waitFor(() => expect(hook.result.current.listo).toBe(true))
    return hook
  }

  it('registrar guarda el token y deja la partida', async () => {
    const { result } = renderHook(() => usePartida())
    fetchMock.mockResolvedValueOnce(respuestaJson(200, { token: 'tok-ana', rol: 'JUGADOR', partida: partidaDeEjemplo('Ana') }))

    let aceptado = false
    await act(async () => {
      aceptado = await result.current.acciones.registrar('Ana', 'secreta123')
    })

    expect(aceptado).toBe(true)
    expect(leerToken()).toBe('tok-ana')
    expect(result.current.partida?.apodo).toBe('Ana')
    expect(result.current.rol).toBe('JUGADOR')
    expect(result.current.error).toBeNull()
  })

  it('entrar con una cuenta de administrador deja el rol y ninguna partida', async () => {
    const { result } = renderHook(() => usePartida())
    fetchMock.mockResolvedValueOnce(respuestaJson(200, { token: 'tok-admin', rol: 'ADMIN', partida: null }))

    await act(async () => {
      await result.current.acciones.entrar('admin', 'clave-larga-1')
    })

    expect(leerToken()).toBe('tok-admin')
    expect(result.current.rol).toBe('ADMIN')
    expect(result.current.partida).toBeNull()
    expect(result.current.listo).toBe(true)
  })

  it('con un token que es de un administrador, un 403 prohibido al cargar deja el rol ADMIN sin error', async () => {
    guardarToken('tok-admin')
    fetchMock.mockResolvedValueOnce(respuestaError(403, 'prohibido', 'Solo para jugadores'))

    const { result } = renderHook(() => usePartida())

    await waitFor(() => expect(result.current.listo).toBe(true))
    expect(result.current.rol).toBe('ADMIN')
    expect(result.current.partida).toBeNull()
    expect(result.current.error).toBeNull()
    expect(leerToken()).toBe('tok-admin')
  })

  it('con token, cargar deja el rol JUGADOR', async () => {
    const { result } = await conPartidaCargada()

    expect(result.current.rol).toBe('JUGADOR')
  })

  it('un 401 sin_sesion en lanzarHechizo limpia todo y deja el aviso, con un solo pedido de red', async () => {
    const { result } = await conPartidaCargada()
    fetchMock.mockResolvedValueOnce(respuestaError(401, 'sin_sesion', 'No hay sesión'))

    await act(() => result.current.acciones.lanzarHechizo(0, 'a'))

    expect(leerToken()).toBeNull()
    expect(result.current.partida).toBeNull()
    expect(result.current.ultimaRonda).toBeNull()
    expect(result.current.rol).toBeNull()
    expect(result.current.error).toBeNull()
    expect(result.current.aviso).toBe('Tu sesión terminó. Volvé a entrar.')
    expect(metodosYRutas()).toEqual(['GET /api/partida', 'POST /api/combates/actual/hechizos'])
  })

  it('un 401 sin_sesion al cargar limpia la sesión, avisa y no reintenta', async () => {
    guardarToken('vencido')
    fetchMock.mockResolvedValueOnce(respuestaError(401, 'sin_sesion', 'No hay sesión'))

    const { result } = renderHook(() => usePartida())

    await waitFor(() => expect(result.current.listo).toBe(true))
    expect(leerToken()).toBeNull()
    expect(result.current.aviso).toBe('Tu sesión terminó. Volvé a entrar.')
    expect(result.current.partida).toBeNull()
    expect(metodosYRutas()).toEqual(['GET /api/partida'])
  })

  it('el aviso se borra al enviar el formulario de entrar', async () => {
    guardarToken('vencido')
    fetchMock.mockResolvedValueOnce(respuestaError(401, 'sin_sesion', 'No hay sesión'))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.aviso).not.toBeNull())
    fetchMock.mockResolvedValueOnce(respuestaJson(200, { token: 'nuevo', rol: 'JUGADOR', partida: partidaDeEjemplo('Ana') }))

    await act(async () => {
      await result.current.acciones.entrar('Ana', 'secreta123')
    })

    expect(result.current.aviso).toBeNull()
    expect(result.current.partida?.apodo).toBe('Ana')
  })

  it('un 401 credenciales_invalidas es un error del formulario y no borra el token previo', async () => {
    const { result } = await conPartidaCargada()
    fetchMock.mockResolvedValueOnce(respuestaError(401, 'credenciales_invalidas', 'Apodo o contraseña incorrectos'))

    await act(async () => {
      await result.current.acciones.entrar('Ana', 'equivocada')
    })

    expect(leerToken()).toBe(TOKEN_DE_PRUEBA)
    expect(result.current.error).toMatchObject({ status: 401, codigo: 'credenciales_invalidas' })
    expect(result.current.aviso).toBeNull()
    expect(mensajeParaElJugador(result.current.error!)).toBe('Apodo o contraseña incorrectos')
  })

  it('cerrarSesion llama al servidor, olvida el token y limpia el estado', async () => {
    const { result } = await conPartidaCargada()
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }))

    await act(() => result.current.acciones.cerrarSesion())

    expect(metodosYRutas()).toEqual(['GET /api/partida', 'DELETE /api/sesiones/actual'])
    expect(leerToken()).toBeNull()
    expect(result.current.partida).toBeNull()
    expect(result.current.rol).toBeNull()
    expect(result.current.aviso).toBeNull()
  })

  it('cerrarSesion limpia igual aunque el servidor falle', async () => {
    const { result } = await conPartidaCargada()
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))

    await act(() => result.current.acciones.cerrarSesion())

    expect(leerToken()).toBeNull()
    expect(result.current.partida).toBeNull()
    expect(result.current.rol).toBeNull()
    expect(result.current.error).toBeNull()
  })
})

describe('usePartida: reintentar y cerrar sesión', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    olvidarSesion()
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  function metodosYRutas() {
    return fetchMock.mock.calls.map(([url, init]) => `${init?.method} ${new URL(String(url)).pathname}`)
  }

  it('reintentar_sin_token_no_hace_ningun_pedido', async () => {
    const { result } = renderHook(() => usePartida())
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))
    await act(async () => {
      await result.current.acciones.registrar('Ana', 'secreta123')
    })
    expect(result.current.error?.status).toBe(0)

    await act(() => result.current.acciones.reintentar())

    expect(metodosYRutas()).toEqual(['POST /api/jugadores'])
    expect(result.current.error).toBeNull()
    expect(result.current.aviso).toBeNull()
    expect(result.current.listo).toBe(true)
  })

  it('cerrar_sesion_se_ignora_con_un_pedido_en_vuelo', async () => {
    conSesion()
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    let terminar!: (r: Response) => void
    fetchMock.mockReturnValueOnce(new Promise<Response>((resolver) => (terminar = resolver)))
    let combate!: Promise<boolean>
    await act(async () => {
      combate = result.current.acciones.iniciarCombate('c1-slime-sql')
    })

    await act(() => result.current.acciones.cerrarSesion())

    expect(metodosYRutas()).toEqual(['GET /api/partida', 'POST /api/combates'])
    expect(leerToken()).toBe(TOKEN_DE_PRUEBA)
    await act(async () => {
      terminar(respuestaJson(200, { ...partidaDeEjemplo('Ana'), puedeBajar: true }))
      await combate
    })
    expect(result.current.partida?.puedeBajar).toBe(true)
    expect(leerToken()).toBe(TOKEN_DE_PRUEBA)
  })

  it('doble_clic_en_cerrar_sesion_manda_un_solo_delete', async () => {
    conSesion()
    fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo('Ana')))
    const { result } = renderHook(() => usePartida())
    await waitFor(() => expect(result.current.listo).toBe(true))
    let terminar!: (r: Response) => void
    fetchMock.mockReturnValueOnce(new Promise<Response>((resolver) => (terminar = resolver)))

    let primera!: Promise<void>
    await act(async () => {
      primera = result.current.acciones.cerrarSesion()
      void result.current.acciones.cerrarSesion()
    })
    expect(result.current.cargando).toBe(true)
    await act(async () => {
      terminar(new Response(null, { status: 204 }))
      await primera
    })

    expect(metodosYRutas()).toEqual(['GET /api/partida', 'DELETE /api/sesiones/actual'])
    expect(leerToken()).toBeNull()
    expect(result.current.partida).toBeNull()
    expect(result.current.cargando).toBe(false)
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

  it.each([
    ['credenciales_invalidas', 401, 'Apodo o contraseña incorrectos'],
    ['demasiados_pedidos', 429, 'Hiciste demasiados intentos. Esperá un momento.'],
  ])('un %s se muestra con el mensaje del servidor', (codigo, status, mensaje) => {
    expect(mensajeParaElJugador(new ErrorDeApi(status, codigo, mensaje))).toBe(mensaje)
  })

  it('el rechazo del apodo se muestra con el mensaje del servidor', () => {
    const error = new ErrorDeApi(400, 'datos_invalidos', 'El apodo debe tener entre 1 y 20 caracteres')

    expect(mensajeParaElJugador(error)).toBe('El apodo debe tener entre 1 y 20 caracteres')
  })
})
