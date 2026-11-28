import { render } from '@testing-library/react'
import type { ReactNode } from 'react'
import type { Mock } from 'vitest'
import App from '../App'
import type { VistaPartida } from '../api/tipos'
import { olvidarJugador } from '../estado/jugadorId'
import type { Motor } from '../sonido/motor'
import { SonidoProvider } from '../sonido/SonidoContexto'
import { respuestaJson } from './ayudas'

interface Opciones {
  /** Con un motor, la app se dibuja dentro de su proveedor de sonido; sin él, no hay sonido (como sin Web Audio). */
  motor?: Motor
}

/** Dibuja la app con la partida que el servidor (simulado) devuelve al cargar. */
export function montarApp(fetchMock: Mock<typeof fetch>, partida: VistaPartida, { motor }: Opciones = {}) {
  olvidarJugador()
  fetchMock.mockResolvedValueOnce(respuestaJson(200, partida))
  if (motor === undefined) return render(<App />)
  return render(<App />, { wrapper: ({ children }: { children: ReactNode }) => <SonidoProvider motor={motor}>{children}</SonidoProvider> })
}

/** Las llamadas hechas a la API como "MÉTODO /ruta", para comprobar qué se pidió. */
export function llamadas(fetchMock: Mock<typeof fetch>): string[] {
  return fetchMock.mock.calls.map(([url, init]) => `${init?.method} ${new URL(String(url)).pathname}`)
}

export function cuerpoDeLlamada(fetchMock: Mock<typeof fetch>, indice: number): unknown {
  return JSON.parse(fetchMock.mock.calls[indice][1]!.body as string)
}
