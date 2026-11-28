// El diagrama de capas de la sala de cada calabozo: cuatro anillos, las dependencias apuntando hacia el centro,
// y resaltada la zona donde están los problemas que se pelean en ese calabozo. Los textos dicen lo mismo que la
// introducción y el jefe de cada calabozo (backend/adapters/src/main/resources/contenido/calabozo-N.yaml).

export type IdCapa = 'dominio' | 'casos-de-uso' | 'adapters' | 'frameworks'

/** Lo que se resalta: un anillo, la flecha entre casos de uso y persistencia, o todo el diagrama. */
export type Zona = IdCapa | 'flecha' | 'todo'

export interface Capa {
  id: IdCapa
  nombre: string
  detalle: string
  /** La inicial que la identifica dentro del dibujo. */
  letra: string
}

/** Los cuatro anillos, del centro hacia afuera. */
export const CAPAS: readonly Capa[] = [
  { id: 'dominio', nombre: 'Dominio', detalle: 'entidades y reglas', letra: 'D' },
  { id: 'casos-de-uso', nombre: 'Casos de uso', detalle: 'lo que pide la escuela', letra: 'C' },
  { id: 'adapters', nombre: 'Adapters', detalle: 'web, persistencia', letra: 'A' },
  { id: 'frameworks', nombre: 'Frameworks y drivers', detalle: 'Spring, la base, HTTP', letra: 'F' },
]

export const REGLA_DE_DEPENDENCIA = 'Las dependencias apuntan hacia adentro'

export interface ProblemaDelCalabozo {
  zona: Zona
  /** La zona resaltada y cómo se ve, para la descripción del dibujo (que no repite `texto`). */
  resaltado: string
  /** Lo que anda mal ahí, bajo "En este calabozo": una o dos frases cortas que nombran la zona. */
  texto: string
}

export const problemas: Record<number, ProblemaDelCalabozo> = {
  1: {
    zona: 'adapters',
    resaltado: 'el anillo de adapters, inflado hacia adentro sobre los casos de uso y el dominio',
    texto:
      'El anillo de adapters se infla hacia adentro: el controller hace el trabajo de los casos de uso y del dominio. Que traduzca HTTP y delegue.',
  },
  2: {
    zona: 'dominio',
    resaltado: 'el centro, el dominio',
    texto: 'El dominio, en el centro, quedó hueco: entidades de getters y setters, y las reglas afuera. Una entidad con comportamiento cuida lo suyo.',
  },
  3: {
    zona: 'casos-de-uso',
    resaltado: 'el anillo de casos de uso',
    texto: 'En el anillo de casos de uso, un service de cuarenta métodos mezcla todas las intenciones. Se corta: un caso de uso por intención.',
  },
  4: {
    zona: 'flecha',
    resaltado: 'la flecha entre casos de uso y persistencia, dibujada al revés: apunta hacia afuera',
    texto:
      'La flecha entre casos de uso y persistencia apunta hacia afuera: el negocio depende de la persistencia. Con un puerto declarado del lado del caso de uso, la dependencia vuelve a apuntar hacia adentro: el adapter implementa el puerto.',
  },
  5: {
    zona: 'frameworks',
    resaltado: 'el anillo de frameworks, que se derrama hacia el centro',
    texto: 'El anillo de frameworks se derrama hacia el centro: Spring se metió hasta en los casos de uso. Que sea un invitado del borde.',
  },
  6: {
    zona: 'todo',
    resaltado: 'todo el diagrama, con las capas mezcladas',
    texto: 'Todo el diagrama está mezclado: doce años de capas en un mismo bloque. Se ordena de a partes, por el camino que elijas.',
  },
}

/** El problema del calabozo, o null si el número no es el de un calabozo (no se resalta nada). */
export function problemaDelCalabozo(numero: number): ProblemaDelCalabozo | null {
  return Object.hasOwn(problemas, numero) ? problemas[numero] : null
}
