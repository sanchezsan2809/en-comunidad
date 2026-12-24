import { divIcon } from 'leaflet'
import { colorDe } from '../../colores'
import type { Marca } from './puntos'

/** Dibujo del MVP: el color es el tipo; la forma, la gestión; el borde, el papel en la red. */
export function iconoDe({ institucion, esOrigen, esReferente }: Marca) {
  const trazo = esOrigen ? '#122f32' : esReferente ? '#333' : '#fff'
  const ancho = esOrigen ? 4 : esReferente ? 2.5 : 1.5
  const discontinuo = esReferente && !esOrigen ? ' stroke-dasharray="3 2"' : ''
  const estilo = `fill="${colorDe(institucion.tipo)}" stroke="${trazo}" stroke-width="${String(ancho)}"${discontinuo}`
  const lado = esOrigen ? 32 : esReferente ? 28 : 24
  return divIcon({
    className: 'sector-marker',
    html: `<svg viewBox="0 0 28 28" width="${String(lado)}" height="${String(lado)}" aria-hidden="true">${forma(institucion.gestion, estilo)}</svg>`,
    iconSize: [lado, lado],
    iconAnchor: [lado / 2, lado / 2],
  })
}

function forma(gestion: Marca['institucion']['gestion'], estilo: string): string {
  switch (gestion) {
    case 'ESTATAL':
      return `<polygon points="14,3 25,25 3,25" ${estilo}/>`
    case 'COMUNITARIA':
      return `<rect x="4" y="4" width="20" height="20" ${estilo}/>`
    case 'PRIVADA':
      return `<circle cx="14" cy="14" r="10" ${estilo}/>`
    case null:
      return `<polygon points="14,2 26,14 14,26 2,14" ${estilo} fill-opacity="0.35"/>`
  }
}
