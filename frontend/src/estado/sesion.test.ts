import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { guardarToken, leerToken, olvidarSesion } from './sesion'

describe('sesion', () => {
  beforeEach(() => {
    olvidarSesion()
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('sin sesion no hay token', () => {
    expect(leerToken()).toBeNull()
  })

  it('guarda el token en cag.sesion y lo lee', () => {
    guardarToken('abc123')

    expect(localStorage.getItem('cag.sesion')).toBe('abc123')
    expect(leerToken()).toBe('abc123')
  })

  it('olvidarSesion borra el token', () => {
    guardarToken('abc123')

    olvidarSesion()

    expect(localStorage.getItem('cag.sesion')).toBeNull()
    expect(leerToken()).toBeNull()
  })

  describe('sin localStorage', () => {
    beforeEach(() => {
      const roto = {
        getItem: () => {
          throw new Error('Sin acceso')
        },
        setItem: () => {
          throw new Error('Sin acceso')
        },
        removeItem: () => {
          throw new Error('Sin acceso')
        },
      }
      vi.stubGlobal('localStorage', roto)
    })

    it('no lanza y el token vive en memoria', () => {
      expect(() => guardarToken('en-memoria')).not.toThrow()
      expect(leerToken()).toBe('en-memoria')

      expect(() => olvidarSesion()).not.toThrow()
      expect(leerToken()).toBeNull()
    })
  })

  it('si no se puede guardar, el token se sigue leyendo de memoria', () => {
    // Por ejemplo, con el almacenamiento lleno: se puede leer, pero no escribir.
    vi.stubGlobal('localStorage', {
      getItem: () => null,
      setItem: () => {
        throw new Error('Sin lugar')
      },
      removeItem: () => {},
    })

    guardarToken('solo-en-memoria')

    expect(leerToken()).toBe('solo-en-memoria')
  })

  it('al importarse borra la clave vieja cag.jugadorId', async () => {
    localStorage.setItem('cag.jugadorId', '3f2b8c1e-5a4d-4e6f-9b7a-1c2d3e4f5a6b')
    vi.resetModules()

    await import('./sesion')

    expect(localStorage.getItem('cag.jugadorId')).toBeNull()
  })
})
