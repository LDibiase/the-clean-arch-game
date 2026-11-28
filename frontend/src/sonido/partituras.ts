import type { ClaveDeTema, Partitura } from './tipos'

// La música del juego, escrita como datos (ver la notación en `Voz.notas`): cada paso es una corchea y
// cada compás va entre barras. Todas las piezas comparten un motivo, el del Arquitecto: una cuarta que
// sube (E–A), un paso más arriba y la vuelta (B–A). Los tres temas del calabozo (sala, combate y boss) se
// bajan un semitono y se hacen un 4 % más lentos por cada calabozo (ver `ajusteDeCalabozo`); título y
// final suenan siempre igual.
//
// Rangos, para que nada chille ni embarre (los controla partituras.test.ts en los seis calabozos): la
// melodía entre C4 y C6, el bajo desde C2, y las voces no se cruzan.

/**
 * La sala del calabozo: la que más se escucha, mientras se lee. Arpegios lentos que suben y se quedan
 * colgados, una melodía con mucho aire y un bajo que respira. Dieciséis compases (unos 50 s en el
 * primer calabozo) antes de repetirse, y una cadencia a E mayor al final que lleva de vuelta al principio.
 */
const sala: Partitura = {
  idea: 'Tranquila y un poco misteriosa: arpegios lentos, melodía con silencios, sin percusión.',
  tonalidad: 'la menor (con el sol sostenido de la dominante)',
  tonica: 'A',
  escala: ['A', 'B', 'C', 'D', 'E', 'F', 'G', 'G#'],
  pulsosPorMinuto: 76,
  pulsosPorCompas: 4,
  pasosPorPulso: 2,
  voces: [
    {
      papel: 'melodia',
      timbre: 'pulso25',
      volumen: 0.5,
      notas: `
        .:4 E5:2 A5:2 | B5:3 A5 E5:2 .:2 | .:2 C5:2 F5:2 E5 C5 | A4:4 .:4 |
        .:4 E5:2 G5:2 | A5:2 G5 E5 D5:2 .:2 | E5:3 D5 B4:2 .:2 | G#4:4 .:4 |
        .:4 F5:2 A5:2 | C6:3 A5 F5:2 .:2 | E5:4 .:2 C5 D5 | E5:2 A4:2 .:4 |
        .:2 A5:2 G5:2 F5:2 | G5:3 F5 D5:2 .:2 | E5:2 A5:2 B5:4 | G#5:4 .:4`,
    },
    {
      papel: 'armonia',
      timbre: 'pulso125',
      volumen: 0.26,
      notas: `
        A3 C4 E4 A4:3 .:2 | E4 C4:2 A3:2 .:3 | A3 C4 F4 A4:3 .:2 | F4 C4:2 A3:2 .:3 |
        G3 C4 E4 G4:3 .:2 | E4 C4:2 G3:2 .:3 | G#3 B3 E4 G#4:3 .:2 | E4 B3:2 G#3:2 .:3 |
        A3 D4 F4 A4:3 .:2 | F4 D4:2 A3:2 .:3 | A3 C4 E4 A4:3 .:2 | E4 C4:2 A3:2 .:3 |
        A3 C4 F4 A4:3 .:2 | D4 B3:2 G3:2 .:3 | A3 B3 E4 A4:3 .:2 | E4 B3:2 G#3:2 .:3`,
    },
    {
      papel: 'bajo',
      timbre: 'triangulo',
      volumen: 0.75,
      notas: `
        A2:3 . E3:2 A2:2 | A2:6 .:2 | F2:3 . C3:2 F2:2 | F2:6 .:2 |
        C3:3 . G2:2 C3:2 | C3:6 .:2 | E3:3 . B2:2 E3:2 | E3:6 .:2 |
        D3:3 . A2:2 D3:2 | D3:6 .:2 | A2:3 . E3:2 A2:2 | A2:6 .:2 |
        F2:3 . C3:2 F2:2 | G2:3 . D3:2 G2:2 | E3:3 . B2:2 E3:2 | E3:4 B2:2 G#2:2`,
    },
  ],
}

/**
 * El combate: el mismo material y la misma tonalidad que la sala, con un pulso más firme (bajo sincopado,
 * acordes a contratiempo y una percusión suave). Sigue siendo de fondo: el jugador está leyendo código.
 */
const combate: Partitura = {
  idea: 'La sala con pulso: el motivo en la melodía, bajo que empuja sin apurar, percusión suave.',
  tonalidad: 'la menor',
  tonica: 'A',
  escala: ['A', 'B', 'C', 'D', 'E', 'F', 'G', 'G#'],
  pulsosPorMinuto: 100,
  pulsosPorCompas: 4,
  pasosPorPulso: 2,
  voces: [
    {
      papel: 'melodia',
      timbre: 'pulso25',
      volumen: 0.45,
      notas: `
        E5:2 A5:2 B5:3 A5 | E5:4 .:4 | .:4 C5:2 F5:2 | D5:4 .:4 |
        E5:2 A5:2 B5:2 A5 G5 | A5:4 .:4 | .:2 F5:2 E5:2 D5:2 | E5:4 B4:2 G#4:2 |
        A4:2 C5:2 F5:4 | E5:2 C5:2 .:4 | G4:2 C5:2 E5:4 | D5:2 E5:2 .:4 |
        F5:2 A5:2 G5:2 F5:2 | E5:2 D5:2 .:4 | E5:2 A5:2 B5:4 | G#5:4 .:4`,
    },
    {
      papel: 'armonia',
      timbre: 'pulso125',
      volumen: 0.22,
      notas: `
        . C4 . E4 . C4 . E4 | . C4 . E4 . C4 . E4 | . C4 . F4 . C4 . F4 | . B3 . D4 . B3 . D4 |
        . C4 . E4 . C4 . E4 | . C4 . E4 . C4 . E4 | . D4 . F4 . D4 . F4 | . G#3 . B3 . G#3 . B3 |
        . C4 . F4 . C4 . F4 | . C4 . F4 . C4 . F4 | . E4 . G4 . E4 . G4 | . E4 . G4 . E4 . G4 |
        . D4 . F4 . D4 . F4 | . D4 . F4 . D4 . F4 | . B3 . E4 . B3 . E4 | . G#3 . B3 . G#3 . B3`,
    },
    {
      papel: 'bajo',
      timbre: 'triangulo',
      volumen: 0.75,
      notas: `
        A2 . A2 E3 A2 . A2 E3 | A2 . A2 E3 A2 . A2 E3 | F2 . F2 C3 F2 . F2 C3 | G2 . G2 D3 G2 . G2 D3 |
        A2 . A2 E3 A2 . A2 E3 | A2 . A2 E3 A2 . A2 E3 | D3 . D3 A2 D3 . D3 A2 | E3 . E3 B2 E3 . E3 B2 |
        F2 . F2 C3 F2 . F2 C3 | F2 . F2 C3 F2 . F2 C3 | C3 . C3 G2 C3 . C3 G2 | C3 . C3 G2 C3 . C3 G2 |
        D3 . D3 A2 D3 . D3 A2 | D3 . D3 A2 D3 . D3 A2 | E3 . E3 B2 E3 . E3 B2 | E3 . E3 B2 E3 . B2 G#2`,
    },
    {
      papel: 'percusion',
      timbre: 'ruido',
      volumen: 0.3,
      notas: `
        o . x . o . x . | o . x . o . x . | o . x . o . x . | o . x . o . x . |
        o . x . o . x . | o . x . o . x . | o . x . o . x . | o . x . o . x . |
        o . x . o . x . | o . x . o . x . | o . x . o . x . | o . x . o . x . |
        o . x . o . x . | o . x . o . x . | o . x . o . x . | o . x . o . x x`,
    },
  ],
}

/**
 * El jefe: más tensión. El bajo en corcheas constantes, con la segunda menor (B bemol) que oscurece la
 * tonalidad, notas largas de fondo y la melodía más grave que en el combate. La segunda mitad deja la
 * melodía en notas largas para que respire.
 */
const boss: Partitura = {
  idea: 'Tensa y más grave: bajo que empuja en corcheas, la segunda menor A–Bb, melodía en registro medio.',
  tonalidad: 'la menor, con color frigio (B bemol)',
  tonica: 'A',
  escala: ['A', 'Bb', 'B', 'C', 'D', 'E', 'F', 'G', 'G#'],
  pulsosPorMinuto: 112,
  pulsosPorCompas: 4,
  pasosPorPulso: 2,
  voces: [
    {
      papel: 'melodia',
      timbre: 'pulso50',
      volumen: 0.42,
      notas: `
        A4:3 B4 C5:2 B4:2 | Bb4:4 A4:2 .:2 | A4:3 B4 C5:2 E5:2 | D5:4 C5:2 .:2 |
        A4:2 C5:2 F5:3 E5 | D5:4 B4:2 .:2 | A4:2 C5:2 F5:2 E5 D5 | E5:4 .:2 G#4:2 |
        E5:6 .:2 | F5:6 .:2 | E5:4 C5:2 .:2 | D5:6 .:2 |
        C5:4 A4:2 .:2 | B4:6 .:2 | A4:4 C5:2 .:2 | B4:4 .:2 G#4:2`,
    },
    {
      papel: 'armonia',
      timbre: 'pulso125',
      volumen: 0.22,
      notas: `
        E4:6 .:2 | D4:6 .:2 | E4:6 .:2 | F4:6 .:2 |
        C4:6 .:2 | D4:6 .:2 | C4:6 .:2 | B3:6 .:2 |
        E4:6 .:2 | D4:6 .:2 | E4:6 .:2 | F4:6 .:2 |
        C4:6 .:2 | D4:6 .:2 | C4:6 .:2 | B3:6 .:2`,
    },
    {
      papel: 'bajo',
      timbre: 'triangulo',
      volumen: 0.8,
      notas: `
        A2 A2 A3 A2 A2 A2 A3 A2 | Bb2 Bb2 Bb3 Bb2 Bb2 Bb2 Bb3 Bb2 |
        A2 A2 A3 A2 A2 A2 A3 A2 | Bb2 Bb2 Bb3 Bb2 Bb2 Bb2 A2 G2 |
        F2 F2 F3 F2 F2 F2 F3 F2 | G2 G2 G3 G2 G2 G2 G3 G2 |
        F2 F2 F3 F2 F2 F2 F3 F2 | E3 E3 B2 E3 E3 E3 B2 G#2 |
        A2 A2 A3 A2 A2 A2 A3 A2 | Bb2 Bb2 Bb3 Bb2 Bb2 Bb2 Bb3 Bb2 |
        A2 A2 A3 A2 A2 A2 A3 A2 | Bb2 Bb2 Bb3 Bb2 Bb2 Bb2 A2 G2 |
        F2 F2 F3 F2 F2 F2 F3 F2 | G2 G2 G3 G2 G2 G2 G3 G2 |
        F2 F2 F3 F2 F2 F2 F3 F2 | E3 E3 B2 E3 E3 E3 B2 G#2`,
    },
    {
      papel: 'percusion',
      timbre: 'ruido',
      volumen: 0.34,
      notas: `
        o . x . o o x . | o . x . o o x . | o . x . o o x . | o . x . o o x . |
        o . x . o o x . | o . x . o o x . | o . x . o o x . | o . x . o o x . |
        o . x . o o x . | o . x . o o x . | o . x . o o x . | o . x . o o x . |
        o . x . o o x . | o . x . o o x . | o . x . o o x . | o . x . o o x x`,
    },
  ],
}

/**
 * El título: el motivo dicho entero, con un arpegio que sube y baja y un bajo en blancas. Ocho compases que
 * terminan en la dominante y vuelven a empezar.
 */
const titulo: Partitura = {
  idea: 'La presentación del motivo: melódica, con algo de aventura, sin dejar de ser tranquila.',
  tonalidad: 'la menor',
  tonica: 'A',
  escala: ['A', 'B', 'C', 'D', 'E', 'F', 'G', 'G#'],
  pulsosPorMinuto: 88,
  pulsosPorCompas: 4,
  pasosPorPulso: 2,
  voces: [
    {
      papel: 'melodia',
      timbre: 'pulso25',
      volumen: 0.48,
      notas: `
        E5:2 A5:2 B5:3 A5 | A5:3 G5 F5:2 .:2 | E5:2 G5:2 A5:3 G5 | D5:4 .:4 |
        E5:2 A5:2 B5:3 A5 | C6:3 B5 A5:2 .:2 | D5:2 F5:2 A5:2 G5 F5 | E5:3 D5 B4:2 G#4:2`,
    },
    {
      papel: 'armonia',
      timbre: 'pulso125',
      volumen: 0.24,
      notas: `
        A3 C4 E4 A4 E4 C4 A3 . | A3 C4 F4 A4 F4 C4 A3 . | G3 C4 E4 G4 E4 C4 G3 . | G3 B3 D4 G4 D4 B3 G3 . |
        A3 C4 E4 A4 E4 C4 A3 . | A3 C4 F4 A4 F4 C4 A3 . | A3 D4 F4 A4 F4 D4 A3 . | G#3 B3 E4 G#4 E4 B3 G#3 .`,
    },
    {
      papel: 'bajo',
      timbre: 'triangulo',
      volumen: 0.75,
      notas: `
        A2:4 E3:2 A2:2 | F2:4 C3:2 F2:2 | C3:4 G2:2 C3:2 | G2:4 D3:2 G2:2 |
        A2:4 E3:2 A2:2 | F2:4 C3:2 F2:2 | D3:4 A2:2 D3:2 | E3:4 B2:2 G#2:2`,
    },
    {
      papel: 'percusion',
      timbre: 'ruido',
      volumen: 0.22,
      notas: `
        .:2 x .:3 x . | .:2 x .:3 x . | .:2 x .:3 x . | .:2 x .:3 x . |
        .:2 x .:3 x . | .:2 x .:3 x . | .:2 x .:3 x . | .:2 x .:3 x x`,
    },
  ],
}

/**
 * El final: la resolución. El motivo pasa a la mayor, en un compás de tres tiempos que mece. Corta y
 * cálida, para quedar sonando bajito mientras se lee el final y el mapa del tesoro.
 */
const final: Partitura = {
  idea: 'Cálida y en paz: el motivo en la mayor, a tres tiempos, sin percusión.',
  tonalidad: 'la mayor',
  tonica: 'A',
  escala: ['A', 'B', 'C#', 'D', 'E', 'F#', 'G#'],
  pulsosPorMinuto: 72,
  pulsosPorCompas: 3,
  pasosPorPulso: 2,
  voces: [
    {
      papel: 'melodia',
      timbre: 'pulso50',
      volumen: 0.4,
      notas: `
        E5:2 A5:2 B5 A5 | F#5:4 E5 D5 | C#5:2 E5:2 A5:2 | B4:4 .:2 |
        C#5:2 F#5:2 A5:2 | B5:2 A5:2 .:2 | E5:2 D5:2 B4:2 | C#5:4 .:2`,
    },
    {
      papel: 'armonia',
      timbre: 'pulso125',
      volumen: 0.2,
      notas: `
        .:2 C#4 E4 A4 E4 | .:2 D4 F#4 A4 F#4 | .:2 C#4 E4 A4 E4 | .:2 B3 E4 G#4 E4 |
        .:2 C#4 F#4 A4 F#4 | .:2 D4 F#4 A4 F#4 | .:2 B3 E4 G#4 E4 | .:2 C#4 E4 A4 E4`,
    },
    {
      papel: 'bajo',
      timbre: 'triangulo',
      volumen: 0.65,
      notas: `
        A2:4 E3:2 | D3:4 A2:2 | A2:4 E3:2 | E3:4 B2:2 |
        F#2:4 C#3:2 | D3:4 A2:2 | E3:4 B2:2 | A2:4 E3:2`,
    },
  ],
}

export const PARTITURAS: Record<ClaveDeTema, Partitura> = { titulo, sala, combate, boss, final }
