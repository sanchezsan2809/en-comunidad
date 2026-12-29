import type { Catalogos, Efector, GrupoDeDatos, Institucion, Rol, Vigencia } from './api/cliente'

const KM = new Intl.NumberFormat('es-AR', { minimumFractionDigits: 1, maximumFractionDigits: 1 })

export function textoDeDistancia({ distanciaMetros, distanciaAproximada }: Efector): string {
  if (distanciaMetros === null) {
    return 'Ubicación pendiente'
  }
  return `${distanciaAproximada ? '≈ ' : ''}${KM.format(distanciaMetros / 1000)} km`
}

export const textoDeDireccion = (i: Institucion) => i.direccion ?? 'Dirección pendiente'

export const textoDeTematicas = (i: Institucion, catalogos: Catalogos | null) =>
  i.necesidades.map((codigo) => catalogos?.necesidades.find((n) => n.codigo === codigo)?.nombre ?? codigo).join(' · ') ||
  'Por clasificar'

/** Las funciones que forman la red esencial. Vacío si no cumple ninguna. */
export const textoDeFuncionesVisibles = (i: Institucion) =>
  i.funciones
    .filter((f) => f.siempreVisible)
    .map((f) => f.nombre)
    .join(' · ')

export function textoDeGestion(i: Institucion): string {
  switch (i.gestion) {
    case 'ESTATAL':
      return 'Estatal'
    case 'COMUNITARIA':
      return 'Comunitaria'
    case 'PRIVADA':
      return 'Fundación o privada'
    case null:
      return 'Por confirmar'
  }
}

export function textoDelPunto({ punto }: Institucion): string {
  if (punto === null) {
    return 'Coordenadas pendientes'
  }
  switch (punto.precision) {
    case 'MUNICIPAL':
      return 'Punto informado por el Municipio'
    case 'FUENTE':
      return 'Punto publicado en fuente'
    case 'REFERENCIA':
      return 'Referencia aproximada publicada'
    case null:
      return 'Punto publicado · precisión por confirmar'
  }
}

export const NOMBRE_DE_CAMPO: Record<GrupoDeDatos['campo'], string> = {
  TELEFONO: 'Teléfono',
  CORREO: 'Correo',
  INSTAGRAM: 'Instagram',
  CONTACTO: 'Otros contactos',
  HORARIO: 'Horarios',
  DIRECCION: 'Dirección según las fuentes',
  DIRECCION_ANTERIOR: 'Dirección anterior',
  ACLARACION_DE_SEDE: 'Aclaración de la sede',
  FUNCION: 'Función y alcance',
  POBLACION: 'Población destinataria',
  ACTIVIDADES: 'Actividades',
  OBSERVACIONES: 'Observaciones',
  REVISION: 'Notas de la revisión',
}

const DE_CONTACTO: GrupoDeDatos['campo'][] = ['TELEFONO', 'CORREO', 'INSTAGRAM', 'CONTACTO']
export const SIN_CONTACTOS = 'Sin contactos publicados'

export const esDeContacto = ({ campo }: GrupoDeDatos) => DE_CONTACTO.includes(campo)
export const tieneContactos = (datos: readonly GrupoDeDatos[]) => datos.some(esDeContacto)

export const NOMBRE_DE_ESTADO: Record<Vigencia['estado'], string> = {
  CONFIRMADO: 'Confirmado',
  POR_CONFIRMAR: 'Por confirmar',
  DESCARTADO: 'Descartado',
}

/** «2026-12-01» pasa a «1/12/2026». Un año solo queda como está: no se le inventa un día. */
export function textoDeFecha(iso: string): string {
  const [anio, mes, dia] = iso.split('-')
  return mes && dia ? `${String(Number(dia))}/${String(Number(mes))}/${String(anio)}` : iso
}

export function textoDeVigencia({ estado, desde }: Vigencia): string {
  const cuando = desde ? ` desde ${/^\d{4}$/.test(desde) ? '' : 'el '}${textoDeFecha(desde)}` : ''
  return NOMBRE_DE_ESTADO[estado] + (cuando || (estado === 'POR_CONFIRMAR' ? '' : ' · sin fecha'))
}

export function enlaceAlMapa({ punto }: Institucion): string | null {
  return punto
    ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${String(punto.latitud)},${String(punto.longitud)}`)}`
    : null
}

export const plural = (n: number, uno: string, varios: string) => `${String(n)} ${n === 1 ? uno : varios}`

/** El día de hoy como AAAA-MM-DD, en el horario de quien usa la página. */
export function hoy(): string {
  const d = new Date()
  const dos = (n: number) => String(n).padStart(2, '0')
  return `${String(d.getFullYear())}-${dos(d.getMonth() + 1)}-${dos(d.getDate())}`
}

export const NOMBRE_DE_ROL: Record<Rol, string> = {
  CONSULTA: 'Consulta',
  REVISION: 'Revisión',
  ADMINISTRACION: 'Administración',
}
