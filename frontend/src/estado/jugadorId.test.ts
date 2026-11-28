import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { obtenerJugadorId, olvidarJugador } from './jugadorId'

const UUID_CANONICO = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/
const ID_GUARDADO = 'abcdef01-2345-4678-8abc-def012345678'

describe('obtenerJugadorId', () => {
  beforeEach(() => {
    olvidarJugador()
  })

  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('crea un UUID canonico y lo guarda en cag.jugadorId', () => {
    const id = obtenerJugadorId()

    expect(id).toMatch(UUID_CANONICO)
    expect(localStorage.getItem('cag.jugadorId')).toBe(id)
  })

  it('reutiliza el id guardado', () => {
    localStorage.setItem('cag.jugadorId', ID_GUARDADO)

    expect(obtenerJugadorId()).toBe(ID_GUARDADO)
  })

  it.each(['no-es-un-uuid', ID_GUARDADO.toUpperCase(), ''])(
    'reemplaza un valor guardado que no es un UUID canonico (%j)',
    (malo) => {
      localStorage.setItem('cag.jugadorId', malo)

      const id = obtenerJugadorId()

      expect(id).toMatch(UUID_CANONICO)
      expect(id).not.toBe(malo)
      expect(localStorage.getItem('cag.jugadorId')).toBe(id)
    },
  )

  it('sobrevive a un localStorage que lanza y mantiene el mismo id en memoria', () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('bloqueado', 'SecurityError')
    })
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('bloqueado', 'SecurityError')
    })

    const primero = obtenerJugadorId()
    const segundo = obtenerJugadorId()

    expect(primero).toMatch(UUID_CANONICO)
    expect(segundo).toBe(primero)
  })

  describe('sin crypto.randomUUID (contexto no seguro, por ejemplo http por la red local)', () => {
    const UUID_V4 = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/

    beforeEach(() => {
      vi.stubGlobal('crypto', { getRandomValues: crypto.getRandomValues.bind(crypto) })
    })

    afterEach(() => {
      vi.unstubAllGlobals()
    })

    it('arma un UUID v4 canonico con getRandomValues', () => {
      const id = obtenerJugadorId()

      expect(id).toMatch(UUID_V4)
      expect(localStorage.getItem('cag.jugadorId')).toBe(id)
    })

    it('genera ids distintos y mantiene los bits de version y variante', () => {
      const ids = new Set<string>()
      for (let i = 0; i < 50; i++) {
        olvidarJugador()
        const id = obtenerJugadorId()
        expect(id).toMatch(UUID_V4)
        ids.add(id)
      }
      expect(ids.size).toBe(50)
    })
  })

  it('olvidarJugador borra el id guardado', () => {
    const id = obtenerJugadorId()

    olvidarJugador()

    expect(localStorage.getItem('cag.jugadorId')).toBeNull()
    expect(obtenerJugadorId()).not.toBe(id)
  })
})
