import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { guardarToken, olvidarSesion } from '../estado/sesion'
import { partidaDeEjemplo, respuestaError, respuestaJson, simularFetch } from '../test/ayudas'
import * as cliente from './cliente'
import { ErrorDeApi } from './cliente'

describe('cliente de la API', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    olvidarSesion()
    fetchMock = simularFetch()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    vi.unstubAllEnvs()
  })

  function llamada() {
    const [url, init] = fetchMock.mock.calls[0]
    return { url: String(url), init: init as RequestInit }
  }

  it('con sesion manda Authorization Bearer y nunca X-Jugador-Id', async () => {
    guardarToken('tok-123')
    fetchMock.mockImplementation(async () => respuestaJson(200, partidaDeEjemplo()))

    await cliente.verPartida()
    await cliente.bajar()

    for (const [, init] of fetchMock.mock.calls) {
      const headers = (init as RequestInit).headers as Record<string, string>
      expect(headers.Authorization).toBe('Bearer tok-123')
      expect(headers['X-Jugador-Id']).toBeUndefined()
    }
  })

  it('sin sesion no manda Authorization', async () => {
    fetchMock.mockImplementation(async () => respuestaJson(200, { token: 't', rol: 'JUGADOR', partida: partidaDeEjemplo() }))

    await cliente.entrar('Ana', 'secreta123')

    const headers = llamada().init.headers as Record<string, string>
    expect(headers.Authorization).toBeUndefined()
    expect(headers['X-Jugador-Id']).toBeUndefined()
  })

  it('un 204 sin cuerpo resuelve sin error', async () => {
    guardarToken('tok-123')
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }))

    await expect(cliente.cerrarSesion()).resolves.toBeUndefined()
  })

  it('traduce_409_a_ErrorDeApi_con_codigo', async () => {
    fetchMock.mockResolvedValueOnce(respuestaError(409, 'regla_violada', 'No podés bajar todavía'))

    const error = await cliente.bajar().catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ErrorDeApi)
    expect(error).toMatchObject({ status: 409, codigo: 'regla_violada', mensaje: 'No podés bajar todavía' })
  })

  it('fallo_de_red_da_status_0', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'))

    const error = await cliente.verPartida().catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ErrorDeApi)
    expect(error).toMatchObject({ status: 0, codigo: 'sin_conexion' })
  })

  describe('un pedido que no responde', () => {
    /** Un fetch que no termina nunca, salvo que se corte su señal (como hace el navegador). */
    function fetchQueNoResponde() {
      fetchMock.mockImplementation(
        (_url, init) =>
          new Promise<Response>((_resolver, rechazar) => {
            init?.signal?.addEventListener('abort', () => rechazar(new DOMException('Se cortó', 'AbortError')))
          }),
      )
    }

    afterEach(() => {
      vi.useRealTimers()
      vi.restoreAllMocks()
    })

    it('se corta a los 15 segundos con AbortSignal.timeout y da status 0', async () => {
      fetchQueNoResponde()
      const controlador = new AbortController()
      const timeout = vi.spyOn(AbortSignal, 'timeout').mockReturnValue(controlador.signal)

      const pedido = cliente.verPartida().catch((e: unknown) => e)
      expect(timeout).toHaveBeenCalledWith(15000)
      expect(llamada().init.signal).toBe(controlador.signal)
      controlador.abort() // lo que hace el navegador al vencer el plazo

      expect(await pedido).toMatchObject({ status: 0, codigo: 'sin_conexion' })
    })

    it('sin AbortSignal.timeout (Safari viejo) se corta igual, con un temporizador que se limpia al terminar', async () => {
      const original = Object.getOwnPropertyDescriptor(AbortSignal, 'timeout')!
      Object.defineProperty(AbortSignal, 'timeout', { value: undefined, configurable: true })
      vi.useFakeTimers()
      try {
        fetchQueNoResponde()
        const pedido = cliente.verPartida().catch((e: unknown) => e)
        await vi.advanceTimersByTimeAsync(14999)
        expect(fetchMock.mock.calls[0][1]!.signal!.aborted).toBe(false)
        await vi.advanceTimersByTimeAsync(1)
        expect(await pedido).toMatchObject({ status: 0, codigo: 'sin_conexion' })

        fetchMock.mockReset()
        fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo()))
        await cliente.verPartida()
        expect(vi.getTimerCount()).toBe(0)
      } finally {
        Object.defineProperty(AbortSignal, 'timeout', original)
      }
    })
  })

  it('un error que no es JSON (pagina de un proxy) tambien es ErrorDeApi', async () => {
    fetchMock.mockResolvedValueOnce(new Response('<html>Bad Gateway</html>', { status: 502 }))

    const error = await cliente.verPartida().catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ErrorDeApi)
    expect(error).toMatchObject({ status: 502, codigo: 'respuesta_invalida' })
  })

  it('un error con cuerpo vacio tambien es ErrorDeApi', async () => {
    fetchMock.mockResolvedValueOnce(new Response(null, { status: 500 }))

    const error = await cliente.verPartida().catch((e: unknown) => e)

    expect(error).toMatchObject({ status: 500, codigo: 'respuesta_invalida' })
  })

  it('un 200 con cuerpo que no es JSON es ErrorDeApi', async () => {
    fetchMock.mockResolvedValueOnce(new Response('hola', { status: 200 }))

    const error = await cliente.verPartida().catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ErrorDeApi)
    expect(error).toMatchObject({ status: 200, codigo: 'respuesta_invalida' })
  })

  it('un error JSON sin la forma {error, mensaje} tambien es ErrorDeApi', async () => {
    fetchMock.mockResolvedValueOnce(respuestaJson(500, { algo: 'raro' }))

    const error = await cliente.verPartida().catch((e: unknown) => e)

    expect(error).toMatchObject({ status: 500, codigo: 'respuesta_invalida' })
  })

  describe('rutas', () => {
    beforeEach(() => {
      fetchMock.mockImplementation(async () => respuestaJson(200, partidaDeEjemplo()))
    })

    it.each([
      ['registrar', () => cliente.registrar('Ana', 'secreta123'), 'POST', '/api/jugadores', { apodo: 'Ana', contrasena: 'secreta123' }],
      ['entrar', () => cliente.entrar('Ana', 'secreta123'), 'POST', '/api/sesiones', { apodo: 'Ana', contrasena: 'secreta123' }],
      ['cerrarSesion', () => cliente.cerrarSesion(), 'DELETE', '/api/sesiones/actual', undefined],
      ['verPartida', () => cliente.verPartida(), 'GET', '/api/partida', undefined],
      ['iniciarCombate', () => cliente.iniciarCombate('c1-slime-sql'), 'POST', '/api/combates', { enemigoId: 'c1-slime-sql' }],
      ['lanzarHechizo', () => cliente.lanzarHechizo(3, 'b'), 'POST', '/api/combates/actual/hechizos', { ronda: 3, hechizoId: 'b' }],
      ['elegirCamino', () => cliente.elegirCamino('ESTRANGULAR'), 'POST', '/api/combates/actual/camino', { camino: 'ESTRANGULAR' }],
      ['bajar', () => cliente.bajar(), 'POST', '/api/partida/bajar', undefined],
    ])('%s llama a %s %s', async (_nombre, accion, metodo, ruta, cuerpo) => {
      await accion()

      const { url, init } = llamada()
      expect(url).toBe(`http://localhost:8080${ruta}`)
      expect(init.method).toBe(metodo)
      if (cuerpo === undefined) {
        expect(init.body).toBeUndefined()
      } else {
        expect(JSON.parse(init.body as string)).toEqual(cuerpo)
        expect((init.headers as Record<string, string>)['Content-Type']).toBe('application/json')
      }
    })
  })

  describe('URL base', () => {
    it('usa VITE_API_URL sin duplicar la barra final', async () => {
      vi.stubEnv('VITE_API_URL', 'https://api.ejemplo.test:9000//')
      fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo()))

      await cliente.verPartida()

      expect(llamada().url).toBe('https://api.ejemplo.test:9000/api/partida')
    })

    it('usa http://localhost:8080 si VITE_API_URL no esta definida', async () => {
      vi.stubEnv('VITE_API_URL', '')
      fetchMock.mockResolvedValueOnce(respuestaJson(200, partidaDeEjemplo()))

      await cliente.verPartida()

      expect(llamada().url).toBe('http://localhost:8080/api/partida')
    })
  })
})
