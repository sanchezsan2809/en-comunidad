import { useState } from 'react'
import { Color } from '../Color'

/** Lista solo los tipos que se ven en el mapa. Empieza cerrada si la pantalla no tiene lugar de sobra. */
export function Leyenda({ tipos }: { tipos: string[] }) {
  const [abierta] = useState(() => window.matchMedia('(min-width: 1500px)').matches)
  return (
    <details className="type-legend" open={abierta}>
      <summary>Colores por tipo de efector</summary>
      <p>
        <b>Formas por gestión</b>
        <br />▲ Estatal
        <br />■ Comunitaria
        <br />● Fundación o privada
        <br />◇ Gestión por confirmar
      </p>
      <div className="type-legend-items">
        {tipos.map((tipo) => (
          <div key={tipo}>
            <Color tipo={tipo} />
            <span>{tipo}</span>
          </div>
        ))}
      </div>
      <p>
        Borde oscuro: punto de partida.
        <br />
        Borde discontinuo: referente de articulación.
        <br />
        El color siempre conserva el tipo de efector.
      </p>
    </details>
  )
}
