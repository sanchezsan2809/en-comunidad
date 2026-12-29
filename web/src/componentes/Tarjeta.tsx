import type { Efector, Institucion, Red } from '../api/cliente'
import { textoDeDireccion, textoDeDistancia, textoDeFuncionesVisibles } from '../textos'
import { Color } from './Color'

interface Props {
  efector: Efector
  /** Red a la que pertenece. `null` en el listado general. */
  red: Red | null
  /** Sede principal u otra sede de un servicio de la red esencial. */
  referente?: 'principal' | 'otra'
  alAbrir: (institucion: Institucion) => void
}

export function Tarjeta({ efector, red, referente, alAbrir }: Props) {
  const { institucion } = efector
  const fuera = referente && red ? fueraDelAlcance(efector, red) : null
  return (
    <button
      type="button"
      className="result"
      onClick={() => {
        alAbrir(institucion)
      }}
    >
      {referente && <span className="network-family">{textoDeFuncionesVisibles(institucion)}</span>}
      <span className="result-top">
        <strong>{institucion.nombre}</strong>
        {red?.origen && <span className="distance">{textoDeDistancia(efector)}</span>}
      </span>
      <span className="result-meta">
        <Color tipo={institucion.tipo} />
        {institucion.tipo} · {institucion.localidad}
      </span>
      <span className="result-address">{textoDeDireccion(institucion)}</span>
      {referente === 'principal' && (
        <span className="network-badge">
          {efector.distanciaMetros === null ? 'Servicio de articulación' : 'Sede más cercana de este servicio'}
        </span>
      )}
      {fuera && <span className="outside-scope">{fuera} · se mantiene por articulación</span>}
      {institucion.punto === null && (
        <span className="pending-badge">Localidad identificada · sede por confirmar</span>
      )}
    </button>
  )
}

/** Explica por qué un referente aparece aunque no esté en la localidad o en el radio que devolvió la API. */
function fueraDelAlcance({ institucion, distanciaMetros }: Efector, { origen, alcance }: Red): string | null {
  if (!origen) {
    return null
  }
  const otraLocalidad = institucion.localidad !== origen.localidad
  const fueraDelRadio =
    alcance.radioKm !== null && distanciaMetros !== null && distanciaMetros > alcance.radioKm * 1000
      ? `fuera de ${String(alcance.radioKm)} km`
      : null
  if (otraLocalidad) {
    return fueraDelRadio ? `Otra localidad · ${fueraDelRadio}` : 'Otra localidad'
  }
  return fueraDelRadio && `F${fueraDelRadio.slice(1)}`
}
