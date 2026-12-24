import type { Efector, Institucion } from './api/cliente'

const KM = new Intl.NumberFormat('es-AR', { minimumFractionDigits: 1, maximumFractionDigits: 1 })

export function textoDeDistancia({ distanciaMetros, distanciaAproximada }: Efector): string {
  if (distanciaMetros === null) {
    return 'Ubicación pendiente'
  }
  return `${distanciaAproximada ? '≈ ' : ''}${KM.format(distanciaMetros / 1000)} km`
}

export const textoDeDireccion = (i: Institucion) => i.direccion ?? 'Dirección pendiente'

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

export function enlaceAlMapa({ punto }: Institucion): string | null {
  return punto
    ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${String(punto.latitud)},${String(punto.longitud)}`)}`
    : null
}

export const plural = (n: number, uno: string, varios: string) => `${String(n)} ${n === 1 ? uno : varios}`
