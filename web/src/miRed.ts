import type { Institucion } from './api/cliente'

const CLAVE = 'en-comunidad:mi-red:v1'
const CAMPOS = ['id', 'nombre', 'localidad', 'tipo'] as const

/** Lo mínimo para reconocer una ficha. Nunca contactos: la computadora puede ser compartida. */
export type Guardada = Pick<Institucion, (typeof CAMPOS)[number]>

export interface Seleccion {
  guardadas: readonly Guardada[]
  /** `false` si el navegador no deja guardar: la selección dura hasta cerrar la página. */
  persiste: boolean
}

// Solo tiene valor mientras el navegador no deja guardar.
let enMemoria: Seleccion | null = null
let leida: { texto: string | null; seleccion: Seleccion } | null = null

/** Devuelve el mismo objeto mientras no cambie lo guardado, como pide `useSyncExternalStore`. */
export function leerSeleccion(): Seleccion {
  if (enMemoria) {
    return enMemoria
  }
  let texto: string | null
  try {
    texto = window.localStorage.getItem(CLAVE)
  } catch {
    enMemoria = { guardadas: [], persiste: false }
    return enMemoria
  }
  if (!leida || leida.texto !== texto) {
    leida = { texto, seleccion: { guardadas: interpretar(texto), persiste: true } }
  }
  return leida.seleccion
}

const oyentes = new Set<() => void>()

/** También avisa cuando cambia desde otra pestaña. */
export function suscribir(oyente: () => void) {
  const alCambiarOtraPestana = (evento: StorageEvent) => {
    if (evento.key === CLAVE || evento.key === null) {
      oyente()
    }
  }
  oyentes.add(oyente)
  window.addEventListener('storage', alCambiarOtraPestana)
  return () => {
    oyentes.delete(oyente)
    window.removeEventListener('storage', alCambiarOtraPestana)
  }
}

export function agregar({ id, nombre, localidad, tipo }: Institucion) {
  const nueva: Guardada = { id, nombre, localidad, tipo }
  cambiar((guardadas) => (guardadas.some((g) => sonLaMisma(g, nueva)) ? guardadas : [...guardadas, nueva]))
}

export function quitar(quitada: Guardada) {
  cambiar((guardadas) => guardadas.filter((g) => !sonLaMisma(g, quitada)))
}

/** Pone al día los `id` que cambiaron en una exportación nueva. */
export function actualizarIds(directorio: readonly Institucion[]) {
  cambiar((guardadas) => {
    const alDia = guardadas.map((g) => ({ ...g, id: buscarEn(directorio, g)?.id ?? g.id }))
    const sinRepetir = alDia.filter((g, n) => alDia.findIndex((otra) => sonLaMisma(otra, g)) === n)
    const iguales = sinRepetir.length === guardadas.length && sinRepetir.every((g, n) => g.id === guardadas[n]?.id)
    return iguales ? guardadas : sinRepetir
  })
}

export const sonLaMisma = (a: Guardada, b: Guardada) => CAMPOS.every((campo) => a[campo] === b[campo])

/**
 * La institución guardada, si se la reconoce sin dudas. El `id` solo no alcanza: después de una exportación puede ser
 * el de otra. Si cambió, vale la única que tenga igual nombre, localidad y tipo.
 */
export function buscarEn(directorio: readonly Institucion[], guardada: Guardada): Institucion | null {
  const parecidas = directorio.filter((i) => sonLaMisma({ ...i, id: guardada.id }, guardada))
  return parecidas.find((i) => i.id === guardada.id) ?? (parecidas.length === 1 ? (parecidas[0] ?? null) : null)
}

/** Parte de lo que hay guardado ahora, para no borrar lo que agregó otra pestaña. */
function cambiar(calcular: (guardadas: readonly Guardada[]) => readonly Guardada[]) {
  const { guardadas } = leerSeleccion()
  const nuevas = calcular(guardadas)
  if (nuevas === guardadas) {
    return
  }
  try {
    window.localStorage.setItem(CLAVE, JSON.stringify(nuevas))
    enMemoria = null
  } catch {
    enMemoria = { guardadas: nuevas, persiste: false }
  }
  oyentes.forEach((avisar) => {
    avisar()
  })
}

/** Descarta lo que no se entiende y conserva el resto. */
function interpretar(texto: string | null): Guardada[] {
  let valor: unknown
  try {
    valor = JSON.parse(texto ?? '[]')
  } catch {
    return []
  }
  if (!Array.isArray(valor)) {
    return []
  }
  const validas = valor.filter(esGuardada).map(({ id, nombre, localidad, tipo }) => ({ id, nombre, localidad, tipo }))
  return validas.filter((g, n) => validas.findIndex((otra) => sonLaMisma(otra, g)) === n)
}

function esGuardada(valor: unknown): valor is Guardada {
  return (
    typeof valor === 'object' &&
    valor !== null &&
    CAMPOS.every((campo) => typeof (valor as Record<string, unknown>)[campo] === 'string')
  )
}
