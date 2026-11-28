import type {
  VistaCalabozo,
  VistaCombate,
  VistaEnemigo,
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
    partida: partidaEnCombate({ vidaEnemigo: 2 }),
    ...parcial,
  }
}
