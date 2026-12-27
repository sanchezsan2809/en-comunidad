import type { components, paths } from './esquema'

export type Catalogos = components['schemas']['Catalogos']
export type Dato = components['schemas']['Dato']
export type Efector = components['schemas']['Efector']
export type Ficha = components['schemas']['Ficha']
export type Fuente = components['schemas']['Fuente']
export type GrupoDeDatos = components['schemas']['GrupoDeDatos']
export type Institucion = components['schemas']['Institucion']
export type Perimetros = components['schemas']['Localidades']
export type Red = components['schemas']['Red']
export type Vigencia = components['schemas']['Vigencia']
export type CodigoDeNecesidad = Institucion['necesidades'][number]

type Rutas = keyof paths
type Exito<R extends Rutas> = paths[R]['get']['responses'][200]['content']['application/json']
type Parametros<R extends Rutas> = paths[R]['get']['parameters'] extends { query?: infer Q extends object } ? Q : undefined
type EnLaRuta<R extends Rutas> = paths[R]['get']['parameters'] extends { path: infer P extends object } ? P : undefined

interface Opciones<R extends Rutas> {
  /** Valores de las partes variables de la ruta, como `{id}`. */
  ruta?: EnLaRuta<R>
  consulta?: Parametros<R>
  senal?: AbortSignal
}

/** Error de la API, con un `codigo` estable para decidir qué mostrar y un mensaje que puede leer una persona. */
export class ErrorDeApi extends Error {
  readonly codigo: string

  constructor(codigo: string, mensaje: string) {
    super(mensaje)
    this.name = 'ErrorDeApi'
    this.codigo = codigo
  }
}

const sinConexion = () => new ErrorDeApi('sin-conexion', 'No pudimos conectarnos con el directorio de instituciones.')

/** Hace un GET. Las rutas, los parámetros y la respuesta salen del contrato de la API. */
export async function pedir<R extends Rutas>(ruta: R, opciones: Opciones<R> = {}): Promise<Exito<R>> {
  let respuesta: Response
  try {
    respuesta = await fetch(armarUrl(ruta, opciones.ruta, opciones.consulta), {
      headers: { Accept: 'application/json, application/problem+json' },
      signal: opciones.senal ?? null,
    })
  } catch (error) {
    throw fueCancelada(error) ? error : sinConexion()
  }
  if (!respuesta.ok) {
    throw await leerError(respuesta)
  }
  try {
    return (await respuesta.json()) as Exito<R>
  } catch (error) {
    throw fueCancelada(error) ? error : sinConexion()
  }
}

/** Devuelve un `pedir` que cancela su consulta anterior, para que una respuesta vieja no pise a una nueva. */
export function crearConsulta() {
  let anterior: AbortController | undefined
  return <R extends Rutas>(ruta: R, opciones: Omit<Opciones<R>, 'senal'> = {}) => {
    anterior?.abort()
    anterior = new AbortController()
    return pedir(ruta, { ...opciones, senal: anterior.signal })
  }
}

export function fueCancelada(error: unknown): boolean {
  return typeof error === 'object' && error !== null && 'name' in error && error.name === 'AbortError'
}

/** Si la respuesta no es un ProblemDetail, no la escribió la API: es un intermediario que no pudo llegar a ella. */
async function leerError(respuesta: Response): Promise<ErrorDeApi> {
  try {
    const problema: unknown = await respuesta.json()
    if (esProblema(problema)) {
      return new ErrorDeApi(problema.codigo, problema.detail)
    }
  } catch {
    // No era JSON.
  }
  return sinConexion()
}

function esProblema(valor: unknown): valor is { codigo: string; detail: string } {
  return (
    typeof valor === 'object' &&
    valor !== null &&
    'codigo' in valor &&
    typeof valor.codigo === 'string' &&
    'detail' in valor &&
    typeof valor.detail === 'string'
  )
}

function armarUrl(ruta: string, partes: object | undefined, consulta: object | undefined): string {
  const camino = Object.entries(partes ?? {}).reduce(
    (url, [nombre, valor]) => url.replace(`{${nombre}}`, encodeURIComponent(String(valor))),
    ruta,
  )
  const parametros = new URLSearchParams()
  for (const [nombre, valor] of Object.entries(consulta ?? {})) {
    if (valor !== undefined) {
      parametros.set(nombre, String(valor))
    }
  }
  return parametros.size > 0 ? `${camino}?${parametros.toString()}` : camino
}
