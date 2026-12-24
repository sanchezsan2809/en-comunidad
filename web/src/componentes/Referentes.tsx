import type { Institucion, Red } from '../api/cliente'
import { Tarjeta } from './Tarjeta'

interface Props {
  red: Red
  alAbrir: (institucion: Institucion) => void
}

/** Red esencial. Se muestra siempre completa, como la devuelve la API: los filtros no la afectan (RF-07). */
export function Referentes({ red, alAbrir }: Props) {
  const { principales, otrasSedes } = red.redEsencial
  return (
    <section className="network-section" aria-label="Referentes de articulación">
      <div className="results-heading">
        <h2>Referentes de articulación</h2>
        <span className="count">{principales.length + otrasSedes.length}</span>
      </div>
      <p className="small">
        Siempre se muestran, aunque estén fuera de la localidad o de los 5 km. Se destaca la sede más cercana de cada
        servicio; la distancia conserva su valor real.
      </p>
      {principales.map((e) => (
        <Tarjeta key={e.institucion.id} efector={e} red={red} referente="principal" alAbrir={alAbrir} />
      ))}
      {otrasSedes.length > 0 && (
        <details className="network-more">
          <summary>Otras sedes del mismo servicio</summary>
          {otrasSedes.map((e) => (
            <Tarjeta key={e.institucion.id} efector={e} red={red} referente="otra" alAbrir={alAbrir} />
          ))}
        </details>
      )}
    </section>
  )
}
