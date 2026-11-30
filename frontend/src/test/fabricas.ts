import type {
  Camino,
  VistaCalabozo,
  VistaCombate,
  VistaConteo,
  VistaEnemigo,
  VistaEstadisticas,
  VistaHechizo,
  VistaPartida,
  VistaRonda,
  VistaSituacion,
} from '../api/tipos'

export function fabricaEnemigo(parcial: Partial<VistaEnemigo> = {}): VistaEnemigo {
  return {
    id: 'c1-slime-sql',
    nombre: 'Slime de SQL',
    tipo: 'MENOR',
    concepto: 'El acceso a datos no va en el controller',
    vencido: false,
    disponible: false,
    ...parcial,
  }
}

/** Los tres enemigos del calabozo 1: el primero disponible, el boss al final. */
export function enemigosDelCalabozo1(): VistaEnemigo[] {
  return [
    fabricaEnemigo({ disponible: true }),
    fabricaEnemigo({ id: 'c1-duende-validaciones', nombre: 'Duende de Validaciones', concepto: 'Las reglas no van en el controller' }),
    fabricaEnemigo({ id: 'c1-controller-obeso', nombre: 'Controller Obeso', tipo: 'BOSS', concepto: 'Cada cosa en su capa' }),
  ]
}

export function fabricaCalabozo(parcial: Partial<VistaCalabozo> = {}): VistaCalabozo {
  return {
    numero: 1,
    total: 6,
    nombre: 'La Cripta del Controller',
    introduccion: 'En esta cripta los controllers comieron de todo.',
    enemigos: enemigosDelCalabozo1(),
    ...parcial,
  }
}

export function fabricaHechizos(): VistaHechizo[] {
  return [
    { id: 'c', nombre: 'Mover la consulta a un caso de uso con su JdbcTemplate' },
    { id: 'a', nombre: 'Pasar el SQL a un repository, detrás de un caso de uso' },
    { id: 'd', nombre: 'Dejar el SQL en el controller pero con un comentario' },
    { id: 'b', nombre: 'Crear una clase util estática con todas las consultas' },
  ]
}

export function fabricaSituacion(parcial: Partial<VistaSituacion> = {}): VistaSituacion {
  return {
    contexto: 'Secretaría necesitaba la lista de alumnos de cada curso.',
    codigo: '@GetMapping("/cursos/{id}/alumnos")\npublic List<Map<String, Object>> alumnos(Long id) {\n  return jdbc.queryForList("SELECT 1", id);\n}',
    hechizos: fabricaHechizos(),
    ...parcial,
  }
}

export function fabricaCombate(parcial: Partial<VistaCombate> = {}): VistaCombate {
  return {
    enemigoId: 'c1-slime-sql',
    vidaEnemigo: 4,
    vidaMaxima: 4,
    corazones: 5,
    corazonesMaximos: 5,
    estado: 'EN_CURSO',
    // El primer combate de la partida; uno posterior empieza donde iba la cuenta de rondas, no en 0.
    ronda: 0,
    situacion: fabricaSituacion(),
    ...parcial,
  }
}

export function fabricaPartida(parcial: Partial<VistaPartida> = {}): VistaPartida {
  return {
    apodo: 'Ana',
    calabozo: fabricaCalabozo(),
    combate: null,
    puedeBajar: false,
    terminada: false,
    caminoElegido: null,
    repoUrl: null,
    ...parcial,
  }
}

/** Una partida con un combate abierto (por defecto, contra el slime, en curso). */
export function partidaEnCombate(combate: Partial<VistaCombate> = {}): VistaPartida {
  return fabricaPartida({
    calabozo: fabricaCalabozo({ enemigos: enemigosDelCalabozo1().map((e) => ({ ...e, disponible: false })) }),
    combate: fabricaCombate(combate),
  })
}

export function fabricaRonda(parcial: Partial<VistaRonda> = {}): VistaRonda {
  return {
    efectividad: 'CRITICO',
    explicacion: 'El controller ya no sabe que existe una tabla.',
    codigoArreglado: 'return listarAlumnos.ejecutar(id);',
    danio: 2,
    otrasOpciones: [],
    partida: partidaEnCombate({ vidaEnemigo: 2 }),
    ...parcial,
  }
}

/** El último calabozo: los otros jefes ya vencidos y El Monolito (jefe final) listo para enfrentar. */
export function fabricaCalabozoFinal(jefeFinal: Partial<VistaEnemigo> = {}): VistaCalabozo {
  return fabricaCalabozo({
    numero: 6,
    nombre: 'La Cámara del Gran Registro',
    introduccion: 'Al fondo late El Monolito.',
    enemigos: [
      fabricaEnemigo({ id: 'c6-heraldo-big-bang', nombre: 'Heraldo del Big Bang', vencido: true }),
      fabricaEnemigo({
        id: 'c6-monolito',
        nombre: 'El Monolito',
        tipo: 'BOSS_FINAL',
        concepto: 'Migrar sin parar la escuela, de a partes y con red',
        disponible: true,
        ...jefeFinal,
      }),
    ],
  })
}

/** Combate contra El Monolito, con la fase común terminada y esperando que se elija el camino. */
export function combateEsperandoCamino(parcial: Partial<VistaCombate> = {}): VistaCombate {
  return fabricaCombate({
    enemigoId: 'c6-monolito',
    vidaEnemigo: 6,
    vidaMaxima: 14,
    estado: 'ESPERANDO_CAMINO',
    situacion: null,
    ...parcial,
  })
}

/** Una partida contra El Monolito con el combate dado (por defecto, esperando camino). */
export function partidaContraElMonolito(
  combate: VistaCombate | null = combateEsperandoCamino(),
  parcial: Partial<VistaPartida> = {},
): VistaPartida {
  return fabricaPartida({
    calabozo: fabricaCalabozoFinal({ disponible: false }),
    combate,
    ...parcial,
  })
}

/** Una partida terminada por el camino dado, con El Monolito otra vez disponible. */
export function partidaTerminada(camino: Camino = 'ESTRANGULAR', parcial: Partial<VistaPartida> = {}): VistaPartida {
  return fabricaPartida({
    calabozo: fabricaCalabozoFinal(),
    terminada: true,
    caminoElegido: camino,
    repoUrl: 'https://github.com/ejemplo/clean-arch-game',
    ...parcial,
  })
}

export function fabricaConteo(parcial: Partial<VistaConteo> = {}): VistaConteo {
  return { lanzados: 0, criticos: 0, parciales: 0, errores: 0, porcentajeDeCriticos: 0, ...parcial }
}

/** Estadísticas con rondas en los calabozos 1 y 2 y los otros cuatro sin jugar. */
export function fabricaEstadisticas(parcial: Partial<VistaEstadisticas> = {}): VistaEstadisticas {
  return {
    apodo: 'Ana',
    calabozoActual: 6,
    terminada: true,
    caminoElegido: 'ESTRANGULAR',
    total: fabricaConteo({ lanzados: 20, criticos: 10, parciales: 6, errores: 4, porcentajeDeCriticos: 50 }),
    porCalabozo: [
      fabricaConteo({ lanzados: 12, criticos: 6, parciales: 4, errores: 2, porcentajeDeCriticos: 50 }),
      fabricaConteo({ lanzados: 8, criticos: 4, parciales: 2, errores: 2, porcentajeDeCriticos: 50 }),
      fabricaConteo(),
      fabricaConteo(),
      fabricaConteo(),
      fabricaConteo(),
    ],
    combatesPerdidos: 3,
    primeraJugada: '2026-11-01T10:00:00Z',
    ultimaJugada: '2026-11-02T10:00:00Z',
    ...parcial,
  }
}
