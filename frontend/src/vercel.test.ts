import { readFileSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'

// Las cabeceras de seguridad viven en vercel.json y Vercel no se puede probar en local: este test al menos evita que
// alguien las borre sin querer o que la CSP deje de permitir la conexión con el backend.

const archivo = resolve(dirname(fileURLToPath(import.meta.url)), '../vercel.json')
const config = JSON.parse(readFileSync(archivo, 'utf8')) as {
  headers: { source: string; headers: { key: string; value: string }[] }[]
}

const cabeceras = new Map(config.headers.flatMap((regla) => regla.headers.map((h) => [h.key, h.value] as const)))

describe('frontend/vercel.json', () => {
  it('aplica las cabeceras a todas las rutas', () => {
    expect(config.headers.map((regla) => regla.source)).toEqual(['/(.*)'])
  })

  it.each([
    ['X-Content-Type-Options', 'nosniff'],
    ['Referrer-Policy', 'strict-origin-when-cross-origin'],
    ['X-Frame-Options', 'DENY'],
    ['Strict-Transport-Security', 'max-age=31536000; includeSubDomains'],
  ])('define %s', (clave, valor) => {
    expect(cabeceras.get(clave)).toBe(valor)
  })

  it('niega cámara, micrófono y geolocalización', () => {
    const politica = cabeceras.get('Permissions-Policy') ?? ''
    for (const permiso of ['camera', 'microphone', 'geolocation']) expect(politica).toContain(`${permiso}=()`)
  })

  it('la CSP está en modo solo informe y permite conectar con el backend', () => {
    expect(cabeceras.has('Content-Security-Policy')).toBe(false)
    const csp = cabeceras.get('Content-Security-Policy-Report-Only') ?? ''
    expect(csp).toMatch(/connect-src [^;]*https:\/\/backend-production-6f8d26d1\.up\.railway\.app/)
    expect(csp).toContain("script-src 'self'")
    expect(csp).toContain("frame-ancestors 'none'")
  })
})
