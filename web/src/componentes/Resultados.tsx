import type { Institucion } from '../api/cliente'
import type { Resultado } from '../useDirectorio'
import { Tarjeta } from './Tarjeta'

interface Props {
  resultado: Resultado
  alAbrir: (institucion: Institucion) => void
  alProponer: () => void
}

export function Resultados({ resultado: { red, efectores }, alAbrir, alProponer }: Props) {
  const titulo = red ? 'Otros efectores' : 'Instituciones'
  return (
    <section className="results-section" aria-label={titulo}>
      <div className="results-heading">
        <h2>{titulo}</h2>
        <span className="count">{efectores.length}</span>
      </div>
      <p className="small">{contexto(red)}</p>
      {efectores.map((e) => (
        <Tarjeta key={e.institucion.id} efector={e} red={red} alAbrir={alAbrir} />
      ))}
      {efectores.length === 0 && (
        <div className="empty">
          {red
            ? 'No hay otros efectores cargados para estos filtros. Los referentes de articulación se mantienen arriba.'
            : 'No hay instituciones cargadas para estos filtros. Probá quitar alguno o tocá «Ver todo Pilar».'}
        </div>
      )}
      <div className="falta-una">
        ¿Falta una institución?{' '}
        <button type="button" className="save-effector" onClick={alProponer}>
          Proponer una institución
        </button>
      </div>
    </section>
  )
}

function contexto(red: Resultado['red']): string {
  if (red?.origen) {
    return red.alcance.tipo === 'radio'
      ? `Hasta ${String(red.alcance.radioKm)} km · distancia en línea recta`
      : 'Misma localidad · sedes sin punto al final'
  }
  return red?.alcance.localidad ?? 'Todas las localidades'
}
