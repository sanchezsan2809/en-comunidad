import { expect, vi } from 'vitest'
import type { Catalogos, Cobertura, Dato, Efector, Ficha, Historial, Institucion, Perimetros, PorRevisar, Propuesta, Red, Usuario } from './api/cliente'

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
  /** Respuesta de error para el próximo envío de quien revisa. */
  conflicto?: string
  /** Lo que se mandó, en orden. */
  enviados: { metodo: string; ruta: string; cuerpo: unknown }[]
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
      if (/sesion|usuarios|propuestas|historial/.test(ruta)) {
        const metodo = pedido?.method ?? 'GET'
        const cuerpo = typeof pedido?.body === 'string' ? (JSON.parse(pedido.body) as Record<string, unknown>) : {}
        if (metodo !== 'GET') {
          servidor.enviados.push({ metodo, ruta, cuerpo })
          expect(pedido?.headers).toMatchObject({ 'X-XSRF-TOKEN': 'token-de-prueba' })
        }
        return Promise.resolve(responderCuentas(servidor, metodo, ruta, cuerpo))
      }
      pedidas.push(ruta)
      return Promise.resolve(responder(new URL(ruta, 'http://localhost')))
    }),
  )
  return pedidas
}
