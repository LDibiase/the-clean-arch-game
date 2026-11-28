import { existsSync, readFileSync } from 'node:fs'
import { dirname, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'

// El README de la raíz es lo primero que abre quien termina el juego. Si alguien mueve o renombra un archivo al que
// apunta, este test falla en lugar de dejar un enlace roto. Va acá y no en el backend porque es un chequeo de unas
// pocas líneas sobre un archivo de texto, y el frontend ya corre vitest con acceso a node:fs.

const raiz = resolve(dirname(fileURLToPath(import.meta.url)), '../..')
const readme = readFileSync(resolve(raiz, 'README.md'), 'utf8')

/** Destinos de los enlaces de Markdown `[texto](destino)`, sin los externos ni los anclas internas. */
function enlacesRelativos(markdown: string): string[] {
  const destinos = [...markdown.matchAll(/\]\(([^)\s]+)\)/g)].map((m) => m[1])
  return destinos.filter((d) => !/^([a-z][a-z0-9+.-]*:|#)/i.test(d)).map((d) => d.split('#')[0])
}

describe('README.md de la raíz', () => {
  const enlaces = enlacesRelativos(readme)

  it('tiene enlaces relativos para revisar', () => {
    expect(enlaces.length).toBeGreaterThan(20)
  })

  it.each([...new Set(enlaces)])('el enlace %s apunta a algo que existe', (destino) => {
    expect(existsSync(resolve(raiz, decodeURI(destino)))).toBe(true)
  })

  it('las anclas internas apuntan a un título que existe', () => {
    const titulos = [...readme.matchAll(/^#{1,6}\s+(.+)$/gm)].map((m) =>
      m[1]
        .toLowerCase()
        .replace(/[^\p{L}\p{N}\s-]/gu, '')
        .trim()
        .replace(/\s+/g, '-'),
    )
    const anclas = [...readme.matchAll(/\]\(#([^)\s]+)\)/g)].map((m) => m[1])
    for (const ancla of anclas) expect(titulos).toContain(ancla)
  })
})
