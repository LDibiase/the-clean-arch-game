/**
 * Un sprite es una grilla de píxeles: cada carácter de una fila es una clave de la paleta
 * y `.` es transparente. Todas las filas de un sprite miden lo mismo.
 */
export type DefinicionSprite = { paleta: Record<string, string>; filas: string[] }

const desconocido: DefinicionSprite = {
  paleta: { x: '#4a4470', a: '#221e36', q: '#ffd23f' },
  filas: [
    '................',
    '.xxxxxxxxxxxxxx.',
    '.xaaaaaaaaaaaax.',
    '.xaaaaqqqqaaaax.',
    '.xaaaqqaaqqaaax.',
    '.xaaaaaaaqqaaax.',
    '.xaaaaaaqqaaaax.',
    '.xaaaaaqqaaaaax.',
    '.xaaaaaqqaaaaax.',
    '.xaaaaaaaaaaaax.',
    '.xaaaaaqqaaaaax.',
    '.xaaaaaqqaaaaax.',
    '.xaaaaaaaaaaaax.',
    '.xxxxxxxxxxxxxx.',
    '................',
    '................',
  ],
}

const heroe: DefinicionSprite = {
  paleta: { h: '#6a4fd0', s: '#f2c9a0', k: '#14121f', m: '#ece8ff', c: '#3a5fcf', b: '#4a3a2a' },
  filas: [
    '.......hh.......',
    '......hhhh......',
    '.....hhhhhh.....',
    '...hhhhhhhhhh...',
    '.....ssssss.....',
    '.....skssks.....',
    '.....ssssss.....',
    '.....smmmms.....',
    '...cccccccccc...',
    '..cccccccccccc..',
    '..ccscccccccsc..',
    '..cccccccccccc..',
    '..cccccccccccc..',
    '...cccccccccc...',
    '....bbb..bbb....',
    '....bbb..bbb....',
  ],
}

const slimeDeSql: DefinicionSprite = {
  paleta: { g: '#5fcf6b', G: '#2a7a3a', w: '#ffffff', k: '#14121f' },
  filas: [
    '................',
    '................',
    '................',
    '......GGGG......',
    '....GGggggGG....',
    '...GggggggggG...',
    '..GggggggggggG..',
    '..GgwwggggwwgG..',
    '..GgwkggggwkgG..',
    '..GggggggggggG..',
    '.GggggkkkkggggG.',
    '.GggggggggggggG.',
    '.GGggggggggggGG.',
    '..GGGGGGGGGGGG..',
    '................',
    '................',
  ],
}

const duendeDeValidaciones: DefinicionSprite = {
  paleta: { g: '#7fbf4a', G: '#3f7a2a', r: '#d94a4a', w: '#ffffff', k: '#14121f', p: '#7a5a3a' },
  filas: [
    '................',
    '.....rrrrrr.....',
    '....rrrrrrrr....',
    '...rrrrrrrrrr...',
    '..rrrrrrrrrrrr..',
    '..GGGGGGGGGGGG..',
    'GGggggggggggggGG',
    'GgggwkggggwkgggG',
    '.GggggggggggggG.',
    '..GggggGGggggG..',
    '..GggkkkkkkggG..',
    '...GgwkkkkwgG...',
    '....GGGGGGGG....',
    '....pppppppp....',
    '...pppppppppp...',
    '....GGG..GGG....',
  ],
}

// Jefe del calabozo 1: 24x24.
const controllerObeso: DefinicionSprite = {
  paleta: { o: '#14121f', b: '#7a8fb5', s: '#f2c9a0', t: '#d94a4a', w: '#ffffff', k: '#14121f' },
  filas: [
    '........................',
    '..........oooo..........',
    '........oossssoo........',
    '........ooosssoo........',
    '.......osswssswso.......',
    '.......osskssskso.......',
    '.......osssssssso.......',
    '.......osssssssso.......',
    '.....ooooskkkkkoooo.....',
    '....oobboossssoobboo....',
    '...oobbbbbottobbbbboo...',
    '..oobbbbbbbttbbbbbbboo..',
    '..obbbbbbbbttbbbbbbbbo..',
    '..obbbbbbbbttbbwbbbbbo..',
    '..obbbbbbbbttbbbbbbbbo..',
    '..obbbbbbbbttbbbbbbbbo..',
    '..obbbbbbbbttbbwbbbbbo..',
    '..obbbbbbbbbtbbbbbbbbo..',
    '..oobbbbbbbbtbbbbbbboo..',
    '...oobbbbbbbtbwbbbboo...',
    '....oobbbbbbbbbbbboo....',
    '.....ooobbbbbbbbooo.....',
    '.....oooooooooooooo.....',
    '.....ooooo....ooooo.....',
  ],
}

/** Sprites indexados por `enemigo.id`, más `heroe` y `desconocido` (el de reserva). */
export const sprites: Record<string, DefinicionSprite> = {
  heroe,
  desconocido,
  'c1-slime-sql': slimeDeSql,
  'c1-duende-validaciones': duendeDeValidaciones,
  'c1-controller-obeso': controllerObeso,
}
