import type { components, paths } from './esquema'

export type Acuerdo = components['schemas']['Acuerdo']
export type Acuerdos = components['schemas']['Acuerdos']
export type ParteDeAcuerdo = components['schemas']['ParteDeAcuerdo']
export type VersionDeAcuerdo = components['schemas']['VersionDeAcuerdo']
export type HistorialDeAcuerdo = components['schemas']['HistorialDeAcuerdo']
export type Constancia = components['schemas']['Constancia']
export type Catalogos = components['schemas']['Catalogos']
export type Cobertura = components['schemas']['Cobertura']
export type CoberturaPropuesta = components['schemas']['CoberturaPropuesta']
export type ConsultaDeRecorrido = components['schemas']['ConsultaDeRecorrido']
export type Dato = components['schemas']['Dato']
export type Efector = components['schemas']['Efector']
export type Ficha = components['schemas']['Ficha']
export type Fuente = components['schemas']['Fuente']
export type GrupoDeDatos = components['schemas']['GrupoDeDatos']
export type Institucion = components['schemas']['Institucion']
export type CuentaConClave = components['schemas']['CuentaConClave']
export type Rol = Usuario['rol']
export type Usuario = components['schemas']['Usuario']
export type Perimetros = components['schemas']['Localidades']
export type Cambio = components['schemas']['Cambio']
export type Historial = components['schemas']['Historial']
export type PorRevisar = components['schemas']['PropuestaPorRevisar']
export type Propuesta = components['schemas']['Propuesta']
export type PropuestaNueva = components['schemas']['PropuestaNueva']
export type Organismo = components['schemas']['Organismo']
export type Paso = components['schemas']['Paso']
export type Recorrido = components['schemas']['Recorrido']
export type Resolucion = components['schemas']['Resolucion']
export type BorradorDeRecorrido = components['schemas']['BorradorDeRecorrido']
export type DetalleDeVersion = components['schemas']['DetalleDeVersion']
export type DiferenciasDeRecorrido = components['schemas']['DiferenciasDeRecorrido']
export type PasoDeVersion = components['schemas']['PasoDeVersion']
export type VersionDeRecorrido = components['schemas']['VersionDeRecorrido']
export type Situacion = components['schemas']['Situacion']
export type Relevamiento = components['schemas']['Relevamiento']
export type Red = components['schemas']['Red']
export type Vigencia = components['schemas']['Vigencia']
export type CodigoDeNecesidad = Institucion['necesidades'][number]

type Rutas = { [R in keyof paths]: paths[R] extends { get: { responses: { 200: unknown } } } ? R : never }[keyof paths]
type Exito<R extends Rutas> = paths[R]['get']['responses'][200]['content']['application/json']
type Metodo = 'post' | 'put' | 'patch' | 'delete'
type RutasCon<M extends Metodo> = { [R in keyof paths]: paths[R] extends Record<M, object> ? R : never }[keyof paths]
type Cuerpo<R extends keyof paths, M extends Metodo> = paths[R][M] extends {
  requestBody: { content: { 'application/json': infer C } }
}
  ? C
  : undefined
/** Los errores se lanzan, así que no forman parte del resultado. Sin contenido, es `undefined`. */
type Contenido<E> = E extends { content: infer C } ? (C extends { 'application/json': infer J } ? J : never) : undefined
type Resultado<R extends keyof paths, M extends Metodo> = paths[R][M] extends { responses: infer S }
  ? Contenido<S[keyof S]>
  : undefined
type Parametros<R extends Rutas> = paths[R]['get']['parameters'] extends { query?: infer Q extends object } ? Q : undefined
type EnLaRuta<R extends keyof paths, M extends Metodo | 'get'> = paths[R][M] extends { parameters: { path: infer P extends object } }
  ? P
  : undefined

interface Opciones<R extends Rutas> {
  /** Valores de las partes variables de la ruta, como `{id}`. */
  ruta?: EnLaRuta<R, 'get'>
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
  return (await responder(armarUrl(ruta, opciones.ruta, opciones.consulta), { signal: opciones.senal ?? null })) as Exito<R>
}

/**
 * Pide un cambio. Repite en una cabecera el token que la API deja en una cookie: así comprueba que el pedido salió de esta
 * página y no de otro sitio.
 */
export async function enviar<M extends Metodo, R extends RutasCon<M>>(
  metodo: M,
  ruta: R,
  cuerpo: Cuerpo<R, M>,
  enLaRuta?: EnLaRuta<R, M>,
  senal?: AbortSignal,
): Promise<Resultado<R, M>> {
  const intentar = () =>
    responder(armarUrl(ruta, enLaRuta, undefined), {
      method: metodo.toUpperCase(),
      signal: senal ?? null,
      headers: { 'X-XSRF-TOKEN': token() ?? '', ...(cuerpo !== undefined && { 'Content-Type': 'application/json' }) },
      ...(cuerpo !== undefined && { body: JSON.stringify(cuerpo) }),
    })
  if (!token()) {
    await pedir('/api/v1/sesion')
  }
  try {
    return (await intentar()) as Resultado<R, M>
  } catch (error) {
    if (!(error instanceof ErrorDeApi && error.codigo === 'csrf-invalido')) {
      throw error
    }
    // Otra pestaña pudo cambiar el token entre que se leyó y se mandó. El pedido no llegó a procesarse: se repite una vez.
    await pedir('/api/v1/sesion')
    return (await intentar()) as Resultado<R, M>
  }
}

function token(): string | undefined {
  return /(?:^|; )XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1]
}

async function responder(url: string, pedido: RequestInit): Promise<unknown> {
  let respuesta: Response
  try {
    respuesta = await fetch(url, {
      ...pedido,
      headers: { Accept: 'application/json, application/problem+json', ...(pedido.headers as Record<string, string>) },
    })
  } catch (error) {
    throw fueCancelada(error) ? error : sinConexion()
  }
  if (!respuesta.ok) {
    throw await leerError(respuesta)
  }
  try {
    return respuesta.status === 204 ? undefined : await respuesta.json()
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
