import type { Efecto, Timbre } from './tipos'

export interface NotaDeEfecto {
  /** Segundos desde que se pide el efecto. */
  inicio: number
  duracion: number
  nota: string
  /** Si está, la altura se desliza hasta esta nota durante la duración. */
  hasta?: string
  timbre: Exclude<Timbre, 'ruido'>
  volumen: number
}

// Los efectos suenan por encima de la música (ver MEZCLA en motor.ts). Todos cortos; las dos fanfarrias
// (calabozo superado y derrota) un poco más largas. Las alturas en comentario son las del comienzo.
export const EFECTOS: Record<Efecto, NotaDeEfecto[]> = {
  // Golpe crítico: un acorde mayor que sube rápido y brilla (E5–C#6, 659–1109 Hz, con un destello en E6).
  critico: [
    { inicio: 0, duracion: 0.07, nota: 'E5', timbre: 'pulso25', volumen: 0.5 },
    { inicio: 0.06, duracion: 0.07, nota: 'A5', timbre: 'pulso25', volumen: 0.5 },
    { inicio: 0.12, duracion: 0.2, nota: 'C#6', timbre: 'pulso25', volumen: 0.52 },
    { inicio: 0.12, duracion: 0.16, nota: 'E6', timbre: 'pulso125', volumen: 0.16 },
  ],
  // Golpe parcial: dos notas, más suaves y más cortas (C#5–E5, 554–659 Hz).
  parcial: [
    { inicio: 0, duracion: 0.07, nota: 'C#5', timbre: 'pulso50', volumen: 0.34 },
    { inicio: 0.06, duracion: 0.12, nota: 'E5', timbre: 'pulso50', volumen: 0.34 },
  ],
  // Error: un golpe sordo que se hunde (A2 a E2 y A3 a F3, 82–220 Hz). Grave y redondo, no estridente.
  error: [
    { inicio: 0, duracion: 0.26, nota: 'A2', hasta: 'E2', timbre: 'triangulo', volumen: 0.9 },
    { inicio: 0, duracion: 0.16, nota: 'A3', hasta: 'F3', timbre: 'pulso50', volumen: 0.16 },
  ],
  // Enemigo vencido: un arpegio que sube (A4–A5, 440–880 Hz).
  vencido: [
    { inicio: 0, duracion: 0.08, nota: 'A4', timbre: 'pulso25', volumen: 0.42 },
    { inicio: 0.07, duracion: 0.08, nota: 'C#5', timbre: 'pulso25', volumen: 0.42 },
    { inicio: 0.14, duracion: 0.08, nota: 'E5', timbre: 'pulso25', volumen: 0.42 },
    { inicio: 0.21, duracion: 0.17, nota: 'A5', timbre: 'pulso25', volumen: 0.45 },
  ],
  // Calabozo superado: una fanfarria corta con melodía, voz media y bajo, que cierra en la mayor (110–880 Hz).
  calabozoSuperado: [
    { inicio: 0, duracion: 0.11, nota: 'A4', timbre: 'pulso25', volumen: 0.42 },
    { inicio: 0.11, duracion: 0.11, nota: 'C#5', timbre: 'pulso25', volumen: 0.42 },
    { inicio: 0.22, duracion: 0.11, nota: 'E5', timbre: 'pulso25', volumen: 0.42 },
    { inicio: 0.33, duracion: 0.11, nota: 'D5', timbre: 'pulso25', volumen: 0.42 },
    { inicio: 0.44, duracion: 0.2, nota: 'F#5', timbre: 'pulso25', volumen: 0.44 },
    { inicio: 0.66, duracion: 0.11, nota: 'E5', timbre: 'pulso25', volumen: 0.42 },
    { inicio: 0.78, duracion: 0.6, nota: 'A5', timbre: 'pulso25', volumen: 0.46 },
    { inicio: 0, duracion: 0.3, nota: 'E4', timbre: 'pulso125', volumen: 0.2 },
    { inicio: 0.44, duracion: 0.2, nota: 'A4', timbre: 'pulso125', volumen: 0.2 },
    { inicio: 0.78, duracion: 0.6, nota: 'C#5', timbre: 'pulso125', volumen: 0.22 },
    { inicio: 0, duracion: 0.3, nota: 'A2', timbre: 'triangulo', volumen: 0.7 },
    { inicio: 0.44, duracion: 0.2, nota: 'D3', timbre: 'triangulo', volumen: 0.7 },
    { inicio: 0.66, duracion: 0.11, nota: 'E3', timbre: 'triangulo', volumen: 0.7 },
    { inicio: 0.78, duracion: 0.6, nota: 'A2', timbre: 'triangulo', volumen: 0.7 },
  ],
  // Derrota: una figura que cae y se apaga deslizándose (E5 a E4, con el bajo una octava abajo; 165–659 Hz).
  derrota: [
    { inicio: 0, duracion: 0.14, nota: 'E5', timbre: 'pulso50', volumen: 0.36 },
    { inicio: 0.14, duracion: 0.14, nota: 'C5', timbre: 'pulso50', volumen: 0.36 },
    { inicio: 0.28, duracion: 0.14, nota: 'A4', timbre: 'pulso50', volumen: 0.36 },
    { inicio: 0.42, duracion: 0.4, nota: 'G#4', hasta: 'E4', timbre: 'pulso50', volumen: 0.36 },
    { inicio: 0, duracion: 0.42, nota: 'A3', timbre: 'triangulo', volumen: 0.5 },
    { inicio: 0.42, duracion: 0.4, nota: 'E3', hasta: 'C3', timbre: 'triangulo', volumen: 0.5 },
  ],
}

/** Cuánto dura un efecto, en segundos, hasta que termina su última nota. */
export function duracionDe(efecto: Efecto): number {
  return Math.max(...EFECTOS[efecto].map((nota) => nota.inicio + nota.duracion))
}
