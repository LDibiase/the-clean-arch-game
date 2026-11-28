import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { olvidarJugador } from '../estado/jugadorId'
import { partidaDeEjemplo, respuestaError, respuestaJson, simularFetch } from '../test/ayudas'
import * as cliente from './cliente'
import { ErrorDeApi } from './cliente'

const UUID_CANONICO = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/

describe('cliente de la API', () => {
  let fetchMock: ReturnType<typeof simularFetch>

  beforeEach(() => {
    olvidarJugador()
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

  it('envia_el_header_X_Jugador_Id', async () => {
    fetchMock.mockImplementation(async () => respuestaJson(200, partidaDeEjemplo()))

    await cliente.verPartida()
    await cliente.registrar('Ana')

    for (const [, init] of fetchMock.mock.calls) {
      const headers = (init as RequestInit).headers as Record<string, string>
      expect(headers['X-Jugador-Id']).toMatch(UUID_CANONICO)
    }
    const id = (fetchMock.mock.calls[0][1]!.headers as Record<string, string>)['X-Jugador-Id']
    expect((fetchMock.mock.calls[1][1]!.headers as Record<string, string>)['X-Jugador-Id']).toBe(id)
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
      ['registrar', () => cliente.registrar('Ana'), 'POST', '/api/jugadores', { apodo: 'Ana' }],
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
