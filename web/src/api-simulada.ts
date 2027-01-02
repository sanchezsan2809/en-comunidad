import { expect, vi } from 'vitest'
import type { Acuerdo, Catalogos, Cobertura, Dato, DetalleDeVersion, DiferenciasDeRecorrido, Efector, Ficha, Historial, HistorialDeAcuerdo, Institucion, ParteDeAcuerdo, PasoDeVersion, Perimetros, PorRevisar, Propuesta, Recorrido, Red, Relevamiento, Resolucion, Usuario, VersionDeAcuerdo } from './api/cliente'

/** Respuestas ficticias con la forma del contrato. Si la API cambia, dejan de compilar. */

export const institucion = (cambios: Partial<Institucion>): Institucion => ({
  id: '0',
  nombre: 'Institución (ficticia)',
  alias: [],
  localidad: 'Norte',
  tipo: 'Salud',
  direccion: 'Calle Ficticia s/n',
  gestion: 'ESTATAL',
  punto: { latitud: -34.4, longitud: -58.8, precision: 'FUENTE' },
  funciones: [],
  necesidades: ['SALUD'],
  ...cambios,
})

export const CEIBOS = institucion({
  id: '6',
  nombre: 'Escuela Los Ceibos (ficticia)',
  tipo: 'Educación secundaria - común - Estatal',
  alias: ['Secundaria del Ceibal (ficticia)'],
  necesidades: ['CONTINUIDAD_EDUCATIVA'],
})
const FUNCION_LOCAL = { codigo: 'servicio-local', nombre: 'Servicio Local', siempreVisible: false }
export const TREBOL = institucion({
  id: '7',
  nombre: 'Club El Trébol (ficticio)',
  tipo: 'Clubes de barrio',
  gestion: null,
  punto: { latitud: -34.42, longitud: -58.852, precision: 'REFERENCIA' },
  funciones: [FUNCION_LOCAL],
  necesidades: [],
})
export const MERENDERO = institucion({
  id: '8',
  nombre: 'Merendero Solcito (ficticio)',
  tipo: 'Comedores y merenderos',
  direccion: null,
  gestion: null,
  punto: null,
  necesidades: ['ALIMENTACION_Y_APOYO_MATERIAL'],
})
const FUNCION_CULTURA = { codigo: 'cultura', nombre: 'Cultura', siempreVisible: true }
export const CULTURA = institucion({ id: '4', nombre: 'Casa de Cultura Norte (ficticia)', funciones: [FUNCION_CULTURA] })
export const CULTURA_SUR = institucion({
  id: '5',
  nombre: 'Casa de Cultura Sur (ficticia)',
  localidad: 'Sur',
  funciones: [FUNCION_CULTURA],
})

const dato = (valor: string, cambios: Partial<Dato> = {}): Dato => ({
  id: `dato-${valor}`,
  valor,
  fuente: null,
  vigencia: { estado: 'POR_CONFIRMAR', desde: null },
  aclaracion: null,
  ...cambios,
})
const GUIA = { nombre: 'Guía ficticia', enlace: null, fecha: '2024' }
const SITIO = { nombre: 'Sitio ficticio', enlace: 'https://example.com/trebol', fecha: null }

export const cobertura = (cambios: Partial<Cobertura> = {}): Cobertura => ({
  funcion: FUNCION_LOCAL,
  localidades: ['Norte'],
  fuente: GUIA,
  vigencia: { estado: 'POR_CONFIRMAR', desde: null },
  ...cambios,
})

/** El Trébol tiene un caso de cada tipo. Las demás no tienen datos. */
export const ficha = (i: Institucion): Ficha =>
  i.id !== TREBOL.id
    ? { institucion: i, fuentes: [], revisada: null, datos: [], coberturas: [] }
    : {
        institucion: i,
        fuentes: [SITIO],
        revisada: '2026-11-24',
        coberturas: [cobertura()],
        datos: [
          {
            campo: 'TELEFONO',
            fuentesDifieren: false,
            valores: [
              dato('0230-400-0001', { fuente: GUIA, vigencia: { estado: 'DESCARTADO', desde: null } }),
              dato('0230-400-0002', { fuente: SITIO, vigencia: { estado: 'CONFIRMADO', desde: '2026-12-01' } }),
              dato('0230-400-0003', { aclaracion: 'Solo por la mañana.' }),
            ],
          },
          {
            campo: 'HORARIO',
            fuentesDifieren: true,
            valores: [dato('Lunes de 8 a 12', { fuente: GUIA }), dato('Martes de 9 a 13', { fuente: SITIO })],
          },
          { campo: 'DIRECCION', fuentesDifieren: true, valores: [dato('Calle Ficticia 700', { fuente: GUIA })] },
        ],
      }

const CATALOGOS: Catalogos = {
  localidades: ['Norte', 'Sur'],
  tipos: ['Clubes de barrio', 'Comedores y merenderos', 'Salud'],
  necesidades: [
    { codigo: 'SALUD', nombre: 'Salud' },
    { codigo: 'ALIMENTACION_Y_APOYO_MATERIAL', nombre: 'Alimentación y apoyo material' },
  ],
  recurseros: [
    { clave: 'delviso', nombre: 'Consejo Territorial Del Viso', anio: 2026 },
    { clave: 'derqui', nombre: 'Zona Derqui', anio: null },
  ],
  funciones: [FUNCION_CULTURA, FUNCION_LOCAL],
  funcionesAsignables: [
    FUNCION_CULTURA,
    { codigo: 'salud-mental-y-consumos', nombre: 'Salud mental y consumos', siempreVisible: false },
    FUNCION_LOCAL,
  ],
}

const cuadrado = (lon: number, lat: number) => [
  [lon, lat],
  [lon + 0.1, lat],
  [lon + 0.1, lat + 0.1],
  [lon, lat + 0.1],
  [lon, lat],
]
const PERIMETROS: Perimetros = {
  type: 'FeatureCollection',
  features: [
    {
      type: 'Feature',
      properties: { nombre: 'Norte' },
      geometry: { type: 'MultiPolygon', coordinates: [[cuadrado(-58.9, -34.45)]] },
    },
    {
      type: 'Feature',
      properties: { nombre: 'Sur' },
      geometry: { type: 'MultiPolygon', coordinates: [[cuadrado(-58.9, -34.55)]] },
    },
    { type: 'Feature', properties: { nombre: 'Sin perímetro' }, geometry: null },
  ],
}

const efector = (i: Institucion, distanciaMetros: number | null, distanciaAproximada = false): Efector => ({
  institucion: i,
  distanciaMetros,
  distanciaAproximada,
})

const problema = (status: number, codigo: string) =>
  Response.json({ status, codigo, detail: 'Detalle técnico.' }, { status })

function red(origen: Institucion | null, url: URL): Red {
  const radio = url.searchParams.get('alcance') === 'radio'
  const medida = (metros: number) => (origen?.punto ? metros : null)
  const efectores = [efector(TREBOL, medida(849), origen?.punto != null), efector(MERENDERO, null)]
  return {
    origen,
    alcance: radio
      ? { tipo: 'radio', localidad: null, radioKm: 5 }
      : { tipo: 'localidad', localidad: origen?.localidad ?? url.searchParams.get('localidad'), radioKm: null },
    redEsencial: {
      principales: [efector(CULTURA, medida(721))],
      otrasSedes: [efector(CULTURA_SUR, medida(10713))],
    },
    efectores: efectores.filter(
      (e) =>
        e.institucion.id !== origen?.id &&
        !(radio && e.institucion.punto === null) &&
        (!url.searchParams.has('necesidad') ||
          e.institucion.necesidades.some((n) => n === url.searchParams.get('necesidad'))),
    ),
  }
}

export const usuario = (cambios: Partial<Usuario> = {}): Usuario => ({
  id: 'u1',
  correo: 'admin@example.com',
  rol: 'ADMINISTRACION',
  activo: true,
  debeCambiarClave: false,
  institucion: null,
  ...cambios,
})

export const propuesta = (cambios: Partial<Propuesta> = {}): Propuesta => ({
  id: 'p1',
  clase: 'DATO',
  estado: 'PENDIENTE',
  creada: '2026-12-29T15:00:00Z',
  institucion: { id: TREBOL.id, nombre: TREBOL.nombre },
  campo: 'HORARIO',
  atributo: null,
  dato: null,
  anterior: null,
  valor: 'Sábados de 9 a 12',
  alta: null,
  cobertura: null,
  fuente: GUIA,
  pedido: null,
  respuesta: null,
  motivo: null,
  resuelta: null,
  version: 0,
  ...cambios,
})

export const porRevisar = (p: Partial<Propuesta> = {}, cambios: Partial<PorRevisar> = {}): PorRevisar => ({
  propuesta: propuesta(p),
  autor: 'ana@example.com',
  propia: false,
  puedeAprobar: true,
  tieneContactos: false,
  actuales: [],
  valorActual: null,
  coberturaActual: null,
  mismoNombre: [],
  ...cambios,
})

const FUNCION_ZONAL = { codigo: 'servicio-zonal', nombre: 'Servicio Zonal', siempreVisible: false }
const FUNCION_SALUD = { codigo: 'salud-mental-y-consumos', nombre: 'Salud mental y consumos', siempreVisible: false }

const paso = (orden: number, accion: string, cambios: Partial<Recorrido['pasos'][number]> = {}): Recorrido['pasos'][number] => ({
  orden,
  accion,
  pagina: 100 + orden,
  condicion: { edad: null, gestion: null, conEquipoDeOrientacion: null },
  dependeDe: [],
  tenerAMano: [],
  resolucion: null,
  ...cambios,
})

export const resolucion = (cambios: Partial<Resolucion> = {}): Resolucion => ({
  resultado: 'EN_LA_LOCALIDAD',
  funcion: FUNCION_LOCAL,
  organismos: [{ institucion: TREBOL, cobertura: cobertura() }],
  ...cambios,
})

/** Un paso con cada resultado posible. */
export const recorrido = (cambios: Partial<Recorrido['situacion']> = {}): Recorrido => {
  const publicado = cambios.estado === 'PUBLICADO'
  return {
    situacion: {
      codigo: 'situacion-ficticia',
      nombre: 'Situación ficticia',
      aclaracion: 'No cubre otra cosa.',
      version: 1,
      estado: 'BORRADOR',
      ...cambios,
    },
    fuente: { nombre: 'Guía provincial ficticia', enlace: null, fecha: '2023' },
    validadoPor: publicado ? 'Coordinación (ficticia)' : null,
    validado: publicado ? '2026-12-30' : null,
    cuidados: [{ texto: 'Reservar la identidad.', pagina: 201 }],
    pasos: [
      paso(1, 'Escuchar'),
      paso(2, 'Avisar con el EOE', { condicion: { edad: null, gestion: null, conEquipoDeOrientacion: true } }),
      paso(3, 'Informar a la Inspección', { condicion: { edad: null, gestion: 'ESTATAL', conEquipoDeOrientacion: null } }),
      paso(4, 'Coordinar con el Servicio Local', {
        condicion: { edad: 'MENOR_DE_18', gestion: null, conEquipoDeOrientacion: null },
        resolucion: resolucion(),
      }),
      paso(5, 'Buscar a otro organismo', {
        resolucion: resolucion({
          resultado: 'SIN_TERRITORIO',
          organismos: [{ institucion: MERENDERO, cobertura: cobertura({ localidades: [] }) }],
        }),
      }),
      paso(6, 'Recurrir al respaldo', {
        resolucion: resolucion({
          resultado: 'POR_RESPALDO',
          organismos: [{ institucion: CULTURA, cobertura: cobertura({ funcion: FUNCION_ZONAL }) }],
        }),
      }),
      paso(7, 'Contactar a un servicio de salud', {
        tenerAMano: ['Desde cuándo'],
        resolucion: resolucion({ resultado: 'FALTA_CARGAR', funcion: FUNCION_SALUD, organismos: [] }),
      }),
    ],
  }
}

export const CONSTANCIA = { cargo: 'Secretaría (ficticia)', medio: 'NOTA', fecha: '2026-12-20' } as const

export const version = (cambios: Partial<VersionDeAcuerdo> = {}): VersionDeAcuerdo => ({
  numero: 1,
  proposito: 'Talleres para estudiantes',
  vencimiento: '2027-12-31',
  estado: 'VIGENTE',
  vencida: false,
  creada: '2026-12-28T15:00:00Z',
  conformidades: [
    { institucion: CEIBOS.id, forma: 'CUENTA', registrada: '2026-12-28T15:00:00Z', ratificada: null, constancia: null },
    { institucion: TREBOL.id, forma: 'CONSTANCIA', registrada: '2026-12-29T15:00:00Z', ratificada: null, constancia: CONSTANCIA },
  ],
  ...cambios,
})

/** Entre Los Ceibos y El Trébol, vigente. Cada prueba dice qué puede hacer la cuenta. */
export const acuerdo = (cambios: Partial<Acuerdo> = {}): Acuerdo => ({
  id: 'a1',
  situacion: 'VIGENTE',
  partes: [parte(CEIBOS), parte(TREBOL)],
  vigente: version(),
  pendiente: null,
  anteriores: [],
  baja: null,
  borrado: false,
  veHistorial: false,
  puedeProponer: false,
  puedeBorrarTextos: false,
  ...cambios,
})

export const parte = ({ id, nombre }: Institucion, cambios: Partial<ParteDeAcuerdo> = {}): ParteDeAcuerdo => ({
  institucion: { id, nombre },
  contacto: { cargo: `Dirección de ${id}`, via: `0230-400-000${id}` },
  acepta: null,
  decide: null,
  ...cambios,
})

export { dato }

export const CLAVE = 'clave correcta'

/** Lo mínimo de las cuentas. Las pruebas cambian sus valores para simular lo que pasa en el servidor. */
export interface Servidor {
  /** Quién tiene la sesión abierta. */
  sesion: Usuario | null
  usuarios: Usuario[]
  /** Las que ve «Mis propuestas». */
  propuestas?: Propuesta[]
  /** Las que ve quien revisa. */
  bandeja?: PorRevisar[]
  /** Los borradores se ven solo con la sesión de quien revisa. */
  recorridos?: Recorrido[]
  /** Si está, la consulta de un recorrido la espera antes de responder. */
  demora?: (cuerpo: Record<string, unknown>) => Promise<void> | undefined
  sinRecorridos?: boolean
  /** Las que ve administración, con su contenido. */
  versiones?: DetalleDeVersion[]
  diferencias?: DiferenciasDeRecorrido
  /** Los de cualquier institución. Lo que puede hacer la cuenta ya viene en cada uno. */
  acuerdos?: Acuerdo[]
  puedeCargarAcuerdos?: boolean
  sinAcuerdos?: boolean
  /** Respuesta de error para el próximo envío de quien revisa. */
  conflicto?: string
  /** Lo que se mandó, en orden. */
  enviados: { metodo: string; ruta: string; cuerpo: unknown }[]
}

const SIEMPRE: PasoDeVersion['condicion'] = { edad: null, gestion: null, conEquipoDeOrientacion: null }

export const pasoDeVersion = (orden: number, accion: string, cambios: Partial<PasoDeVersion> = {}): PasoDeVersion => ({
  clave: `clave-${accion}`,
  orden,
  accion,
  pagina: 100 + orden,
  condicion: SIEMPRE,
  destino: null,
  tenerAMano: [],
  ...cambios,
})

/** La versión `numero` de la situación ficticia. Su id es `v` y el número. */
export const detalleDeVersion = (
  numero: number,
  estado: DetalleDeVersion['version']['situacion']['estado'] = 'BORRADOR',
  cambios: Partial<DetalleDeVersion> = {},
): DetalleDeVersion => {
  const { situacion, fuente, cuidados } = recorrido({ version: numero, estado })
  const validada = estado !== 'BORRADOR'
  return {
    version: {
      id: `v${String(numero)}`,
      situacion,
      validadoPor: validada ? 'Coordinación (ficticia)' : null,
      validado: validada ? '2026-12-30' : null,
    },
    edicion: 1,
    fuente,
    pasos: [
      pasoDeVersion(1, 'Escuchar'),
      pasoDeVersion(2, 'Avisar', {
        condicion: { edad: 'MENOR_DE_18', gestion: null, conEquipoDeOrientacion: false },
        destino: FUNCION_LOCAL,
        tenerAMano: ['Edad', 'Con quién cuenta'],
      }),
      pasoDeVersion(3, 'Acompañar'),
    ],
    cuidados,
    publicada: null,
    sePuedePublicar: !validada,
    cambios: [],
    ...cambios,
  }
}

/** Como el servidor, pero sin sus reglas: los conflictos se piden con `conflicto`. */
function responderVersiones(servidor: Servidor, metodo: string, ruta: string, cuerpo: Record<string, unknown>): Response {
  const todas = (servidor.versiones ??= [])
  const partes = ruta.split(/[/?]/)
  const id = partes[5]
  if (!id) {
    if (metodo === 'GET') {
      return Response.json({ versiones: todas.map((v) => v.version) })
    }
    const nueva = detalleDeVersion(todas.length + 1, 'BORRADOR', {
      publicada: todas.find((v) => v.version.situacion.estado === 'PUBLICADO')?.version.id ?? null,
      cambios: [{ fecha: '2026-12-30T15:00:00Z', que: 'CREACION', usuario: 'admin@example.com' }],
    })
    servidor.versiones = [nueva, ...todas]
    return Response.json(nueva, { status: 201 })
  }
  const version = todas.find((v) => v.version.id === id)
  if (!version) {
    return problema(404, 'version-inexistente')
  }
  if (partes[6] === 'diferencias') {
    return Response.json(servidor.diferencias ?? { fuente: null, pasos: [], cuidadosNuevos: [], cuidadosQuitados: [] })
  }
  if (metodo === 'GET') {
    return Response.json(version)
  }
  if (servidor.conflicto) {
    return Response.json({ codigo: servidor.conflicto, detail: 'Otra persona cambió esta versión.' }, { status: 409 })
  }
  if (metodo === 'PUT') {
    const pasos = (cuerpo.pasos as (Partial<PasoDeVersion> & { accion: string })[]).map((p, i) =>
      pasoDeVersion(i + 1, p.accion, { ...p, destino: p.destino ? FUNCION_LOCAL : null }),
    )
    const guardada = { ...version, pasos, edicion: version.edicion + 1 }
    servidor.versiones = todas.map((v) => (v === version ? guardada : v))
    return Response.json(guardada)
  }
  const numero = version.version.situacion.version
  const nueva = detalleDeVersion(numero, partes[6] === 'retiro' ? 'RETIRADO' : 'PUBLICADO')
  servidor.versiones = todas.map((v) =>
    v === version ? nueva : v.version.situacion.estado === 'PUBLICADO' ? detalleDeVersion(v.version.situacion.version, 'RETIRADO') : v,
  )
  return Response.json(nueva)
}

/** No imita las reglas del servidor: después de un cambio, el acuerdo queda vigente o dado de baja y sin nada para hacer. */
function responderAcuerdos(servidor: Servidor, metodo: string, ruta: string): Response {
  if (servidor.sinAcuerdos) {
    return problema(500, 'error-interno')
  }
  if (ruta.endsWith('/historial')) {
    const comun = { version: 1, institucion: TREBOL.id, constancia: null, usuario: null }
    return Response.json({
      cambios: [
        { ...comun, id: 'h3', fecha: '2026-12-30T15:00:00Z', que: 'CONTACTO', version: null },
        { ...comun, id: 'h2', fecha: '2026-12-29T15:00:00Z', que: 'CONFORMIDAD', constancia: CONSTANCIA, usuario: 'rita@example.com' },
        { ...comun, id: 'h1', fecha: '2026-12-28T15:00:00Z', que: 'CARGA', institucion: null },
      ],
    } satisfies HistorialDeAcuerdo)
  }
  if (metodo === 'GET') {
    return Response.json({ acuerdos: servidor.acuerdos ?? [], puedeCargar: servidor.puedeCargarAcuerdos ?? false })
  }
  if (servidor.conflicto) {
    return Response.json({ codigo: servidor.conflicto, detail: 'Esta versión ya no está pendiente.' }, { status: 409 })
  }
  const id = ruta.split('/')[4]
  const cambiado = { ...acuerdo(ruta.endsWith('/baja') ? { situacion: 'DE_BAJA', baja: '2026-12-31T15:00:00Z' } : {}), id: id ?? 'a9' }
  servidor.acuerdos = [cambiado, ...(servidor.acuerdos ?? []).filter((a) => a.id !== id)]
  return Response.json(cambiado, { status: id ? 200 : 201 })
}

function responderCuentas(servidor: Servidor, metodo: string, ruta: string, cuerpo: Record<string, unknown>): Response {
  if (ruta === '/api/v1/sesion' && metodo === 'POST') {
    const quien = servidor.usuarios.find((u) => u.correo === cuerpo.correo)
    if (!quien || cuerpo.clave !== CLAVE) {
      return Response.json({ codigo: 'ingreso-incorrecto', detail: 'El correo o la clave no son correctos.' }, { status: 401 })
    }
    servidor.sesion = quien
  } else if (ruta === '/api/v1/sesion' && metodo === 'DELETE') {
    servidor.sesion = null
    return new Response(null, { status: 204 })
  } else if (ruta === '/api/v1/sesion/clave' && servidor.sesion) {
    servidor.sesion = { ...servidor.sesion, debeCambiarClave: false }
  }
  if (ruta.startsWith('/api/v1/sesion')) {
    return Response.json({ usuario: servidor.sesion })
  }
  if (!servidor.sesion) {
    return problema(401, 'sin-sesion')
  }
  if (ruta.includes('/versiones') && !ruta.includes('/acuerdos')) {
    return responderVersiones(servidor, metodo, ruta, cuerpo)
  }
  if (ruta.includes('/acuerdos')) {
    return responderAcuerdos(servidor, metodo, ruta)
  }
  if (/\/(aprobacion|rechazo|pedido-de-datos)$/.test(ruta)) {
    if (servidor.conflicto) {
      return Response.json({ codigo: servidor.conflicto, detail: 'Otra persona ya cambió esta propuesta.' }, { status: 409 })
    }
    servidor.bandeja = []
    return Response.json(propuesta())
  }
  if (ruta.startsWith('/api/v1/propuestas?estado=')) {
    const estado = ruta.split('=')[1]
    return Response.json({ propuestas: (servidor.bandeja ?? []).filter((p) => p.propuesta.estado === estado) })
  }
  if (ruta.endsWith('/historial')) {
    return Response.json({
      cargaInicial: true,
      cambios: [
        {
          id: 'c1',
          fecha: '2026-12-30T15:00:00Z',
          que: 'GESTION',
          valorAnterior: 'PRIVADA',
          valorNuevo: 'COMUNITARIA',
          vigencia: 'CONFIRMADO',
          fuente: GUIA,
          autor: 'ana@example.com',
          revisor: 'ana@example.com',
          rolDelRevisor: 'REVISION',
        },
        {
          id: 'c2',
          fecha: '2026-12-29T15:00:00Z',
          que: 'COBERTURA',
          valorAnterior: 'Niñez: Norte',
          valorNuevo: null,
          vigencia: 'DESCARTADO',
          fuente: GUIA,
          autor: 'ana@example.com',
          revisor: 'rita@example.com',
          rolDelRevisor: 'REVISION',
        },
      ],
    } satisfies Historial)
  }
  if (ruta.startsWith('/api/v1/propuestas')) {
    // No imita las reglas del servidor: las pruebas miran lo que se mandó.
    if (metodo === 'POST') {
      servidor.propuestas = [propuesta(), ...(servidor.propuestas ?? []).filter((p) => p.id !== 'p1')]
    }
    return Response.json(metodo === 'GET' ? { propuestas: servidor.propuestas ?? [] } : propuesta())
  }
  if (metodo === 'GET') {
    return Response.json({ usuarios: servidor.usuarios })
  }
  const { institucion: representada, generarClave, ...cambios } = cuerpo
  const id = metodo === 'POST' ? `u${String(servidor.usuarios.length + 1)}` : ruta.split('/').at(-1)
  const elegida = [CEIBOS, TREBOL].find((i) => i.id === representada)
  const cambiado = {
    ...(servidor.usuarios.find((u) => u.id === id) ?? usuario({ debeCambiarClave: true })),
    ...cambios,
    ...(representada !== undefined && { institucion: elegida ? { id: elegida.id, nombre: elegida.nombre } : null }),
    id,
  } as Usuario
  servidor.usuarios = [...servidor.usuarios.filter((u) => u.id !== id), cambiado]
  return Response.json({ usuario: cambiado, claveTemporal: metodo === 'POST' || generarClave ? 'abcd-efgh-jkmn-pqrs' : null })
}

async function responderRecorridos(servidor: Servidor, cuerpo: Record<string, unknown> | null): Promise<Response> {
  const revisa = servidor.sesion && servidor.sesion.rol !== 'CONSULTA'
  const visibles = (servidor.recorridos ?? []).filter((r) => revisa || r.situacion.estado === 'PUBLICADO')
  if (!cuerpo) {
    return Response.json({ situaciones: visibles.map((r) => r.situacion) })
  }
  await servidor.demora?.(cuerpo)
  const elegido = visibles.find((r) => r.situacion.codigo === cuerpo.situacion && r.situacion.version === cuerpo.version)
  if (servidor.sinRecorridos || !elegido) {
    return problema(servidor.sinRecorridos ? 500 : 404, 'recorrido-inexistente')
  }
  const { edad, gestion, conEquipoDeOrientacion } = cuerpo.contexto as Partial<Recorrido['pasos'][number]['condicion']>
  const pasos = elegido.pasos
    .filter(
      ({ condicion: c }) =>
        (!c.edad || !edad || c.edad === edad) &&
        (!c.gestion || !gestion || c.gestion === gestion) &&
        (c.conEquipoDeOrientacion === null ||
          conEquipoDeOrientacion == null ||
          c.conEquipoDeOrientacion === conEquipoDeOrientacion),
    )
    .map((p) => ({
      ...p,
      dependeDe: [
        ...(p.condicion.edad && !edad ? (['EDAD'] as const) : []),
        ...(p.condicion.gestion && !gestion ? (['GESTION'] as const) : []),
        ...(p.condicion.conEquipoDeOrientacion !== null && conEquipoDeOrientacion == null
          ? (['EQUIPO_DE_ORIENTACION'] as const)
          : []),
      ],
    }))
  return Response.json({ ...elegido, pasos } satisfies Recorrido)
}

/** Un caso de cada estado. En el Sur, Servicio Local se resuelve con el respaldo. */
function relevamiento(localidad: string | null): Relevamiento {
  const estados = (todos: Relevamiento['funciones'][number]['estados']) =>
    todos.filter((e) => !localidad || !e.localidad || e.localidad === localidad)
  return {
    localidad,
    fichas: localidad ? 3 : 4,
    sinCoordenadas: 1,
    necesidades: [
      { necesidad: 'SALUD', fichas: 2 },
      { necesidad: 'ALIMENTACION_Y_APOYO_MATERIAL', fichas: 0 },
    ],
    funciones: [
      {
        funcion: FUNCION_CULTURA,
        distrital: false,
        instituciones: [{ id: CULTURA.id, nombre: CULTURA.nombre, territorio: [] }],
        estados: estados([
          { localidad: 'Norte', estado: 'SIN_TERRITORIO', respaldo: null },
          { localidad: 'Sur', estado: 'SIN_TERRITORIO', respaldo: null },
        ]),
      },
      {
        funcion: { codigo: 'mediacion', nombre: 'Mediación', siempreVisible: false },
        distrital: true,
        instituciones: [],
        estados: [{ localidad: null, estado: 'SIN_CARGAR', respaldo: null }],
      },
      {
        funcion: FUNCION_LOCAL,
        distrital: false,
        instituciones: localidad === 'Sur' ? [] : [{ id: TREBOL.id, nombre: TREBOL.nombre, territorio: ['Norte'] }],
        estados: estados([
          { localidad: 'Norte', estado: 'CUBIERTA', respaldo: null },
          { localidad: 'Sur', estado: 'SIN_CARGAR', respaldo: FUNCION_ZONAL },
        ]),
      },
    ],
  }
}

/** Reemplaza `fetch` por una API mínima. Devuelve las rutas pedidas, en orden. */
export function simularApi(servidor: Servidor = { sesion: null, usuarios: [], enviados: [] }): string[] {
  document.cookie = 'XSRF-TOKEN=token-de-prueba'
  const todas = [CEIBOS, TREBOL, MERENDERO, CULTURA]
  const pedidas: string[] = []
  const responder = (url: URL): Response => {
    const { pathname, searchParams } = url
    if ([...searchParams.values()].includes('INVENTADA')) {
      return problema(400, 'parametro-invalido')
    }
    if (pathname === '/api/v1/catalogos') {
      return Response.json(CATALOGOS)
    }
    if (pathname === '/api/v1/localidades') {
      return Response.json(PERIMETROS)
    }
    if (pathname === '/api/v1/instituciones') {
      const q = searchParams.get('q')?.toLowerCase()
      const conPunto = searchParams.get('conPunto')
      const instituciones = todas.filter(
        (i) =>
          (!q || i.nombre.toLowerCase().includes(q)) && (!conPunto || String(i.punto !== null) === conPunto),
      )
      return Response.json({ total: instituciones.length, instituciones })
    }
    if (pathname === '/api/v1/relevamiento') {
      return Response.json(relevamiento(searchParams.get('localidad')))
    }
    if (pathname === '/api/v1/red') {
      return Response.json(red(null, url))
    }
    const vista = todas.find((i) => pathname === `/api/v1/instituciones/${i.id}`)
    if (vista) {
      return Response.json(ficha(vista))
    }
    const origen = todas.find((i) => pathname === `/api/v1/instituciones/${i.id}/red`)
    if (!origen) {
      return problema(404, 'institucion-inexistente')
    }
    return searchParams.get('alcance') === 'radio' && !origen.punto
      ? problema(422, 'sede-sin-coordenadas')
      : Response.json(red(origen, url))
  }
  vi.stubGlobal(
    'fetch',
    vi.fn((ruta: string, pedido?: RequestInit) => {
      if (/sesion|usuarios|propuestas|historial|acuerdos|recorridos\/versiones/.test(ruta)) {
        const metodo = pedido?.method ?? 'GET'
        const cuerpo = typeof pedido?.body === 'string' ? (JSON.parse(pedido.body) as Record<string, unknown>) : {}
        if (metodo !== 'GET') {
          servidor.enviados.push({ metodo, ruta, cuerpo })
          expect(pedido?.headers).toMatchObject({ 'X-XSRF-TOKEN': 'token-de-prueba' })
        }
        return Promise.resolve(responderCuentas(servidor, metodo, ruta, cuerpo))
      }
      if (ruta.startsWith('/api/v1/recorridos/')) {
        const cuerpo = typeof pedido?.body === 'string' ? (JSON.parse(pedido.body) as Record<string, unknown>) : null
        if (cuerpo) {
          expect(pedido?.headers).toMatchObject({ 'X-XSRF-TOKEN': 'token-de-prueba' })
        }
        return responderRecorridos(servidor, cuerpo)
      }
      pedidas.push(ruta)
      return Promise.resolve(responder(new URL(ruta, 'http://localhost')))
    }),
  )
  return pedidas
}
