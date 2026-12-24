import type { Ref } from 'react'
import type { Institucion } from '../api/cliente'

interface Props {
  ref: Ref<HTMLDivElement>
  institucion: Institucion
  alVerFicha: (institucion: Institucion) => void
}

export function PuntoDePartida({ ref, institucion, alVerFicha }: Props) {
  return (
    <div ref={ref} className="anchor-card" role="group" aria-label="Punto de partida" tabIndex={-1}>
      <span className="eyebrow">PUNTO DE PARTIDA</span>
      <strong>{institucion.nombre}</strong>
      <span className="anchor-detail">
        {institucion.localidad} · {institucion.tipo}
        {institucion.punto === null && ' · sede exacta pendiente'}
      </span>
      <button
        type="button"
        className="save-effector"
        onClick={() => {
          alVerFicha(institucion)
        }}
      >
        Ver ficha
      </button>
    </div>
  )
}
