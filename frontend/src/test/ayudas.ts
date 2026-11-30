import { vi, type Mock } from 'vitest'
import type { VistaPartida } from '../api/tipos'
import { guardarToken, olvidarSesion } from '../estado/sesion'

export function respuestaJson(status: number, cuerpo: unknown): Response {
  return new Response(JSON.stringify(cuerpo), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

export function respuestaError(status: number, error: string, mensaje: string): Response {
  return respuestaJson(status, { error, mensaje })
}

export const TOKEN_DE_PRUEBA = 'token-de-prueba'

/** El navegador ya tiene una sesión abierta: la app pide la partida al cargar. */
export function conSesion(token = TOKEN_DE_PRUEBA): void {
  guardarToken(token)
}

/** El navegador no tiene sesión: la app muestra el título sin pedir nada. */
export function sinSesion(): void {
  olvidarSesion()
}

/** Reemplaza `fetch` global por un mock que cada test programa. */
export function simularFetch(): Mock<typeof fetch> {
  const mock = vi.fn<typeof fetch>()
  vi.stubGlobal('fetch', mock)
  return mock
}

export function partidaDeEjemplo(apodo = 'Ana'): VistaPartida {
  return {
    apodo,
    calabozo: {
      numero: 1,
      total: 1,
      nombre: 'La Cripta del Controller',
      introduccion: 'Un controller que hace de todo.',
      enemigos: [
        {
          id: 'c1-slime-sql',
          nombre: 'Slime de SQL',
          tipo: 'MENOR',
          concepto: 'El acceso a datos no va en el controller',
          vencido: false,
          disponible: true,
        },
      ],
    },
    combate: null,
    puedeBajar: false,
    terminada: false,
    caminoElegido: null,
    repoUrl: null,
  }
}
