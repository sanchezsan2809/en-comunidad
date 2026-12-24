import { useEffect, useRef } from 'react'
import type { Catalogos, Institucion } from '../api/cliente'
import { llevarA } from '../desplazar'
import { enlaceAlMapa, textoDeDireccion, textoDeGestion, textoDelPunto } from '../textos'
import { Color } from './Color'

interface Props {
  institucion: Institucion
  catalogos: Catalogos | null
  esOrigen: boolean
  alCerrar: () => void
  alUsarComoOrigen: (institucion: Institucion) => void
}

/** Datos públicos de una institución. Los contactos llegan en el entregable 2. */
export function Ficha({ institucion, catalogos, esOrigen, alCerrar, alUsarComoOrigen }: Props) {
  const seccion = useRef<HTMLElement>(null)
  const mapa = enlaceAlMapa(institucion)
  const necesidades = institucion.necesidades.map(
    (codigo) => catalogos?.necesidades.find((n) => n.codigo === codigo)?.nombre ?? codigo,
  )

  useEffect(() => {
    llevarA(seccion.current)
  }, [institucion.id])

  return (
    <section ref={seccion} className="detail-section" aria-label="Ficha del efector" tabIndex={-1}>
      <button type="button" className="light-button" onClick={alCerrar}>
        Cerrar ficha
      </button>
      <h3>{institucion.nombre}</h3>
      <div className="popup-category">
        <Color tipo={institucion.tipo} />
        {institucion.tipo} · {institucion.localidad}
      </div>
      <div className="detail-address">{textoDeDireccion(institucion)}</div>
      <dl className="facts">
        {institucion.alias.length > 0 && <Dato nombre="También conocida como" valor={institucion.alias.join(' · ')} />}
        <Dato nombre="Gestión" valor={textoDeGestion(institucion)} />
        {institucion.servicioEsencial && (
          <Dato nombre="Servicio de articulación" valor={institucion.servicioEsencial} />
        )}
        <Dato nombre="Temáticas para explorar" valor={necesidades.join(' · ') || 'Por clasificar'} />
        <Dato nombre="Estado del punto" valor={textoDelPunto(institucion)} />
      </dl>
      <p className="small">Las temáticas no garantizan una prestación disponible.</p>
      <div className="popup-actions">
        {!esOrigen && (
          <button
            type="button"
            className="save-effector"
            onClick={() => {
              alUsarComoOrigen(institucion)
            }}
          >
            Usar como punto de partida
          </button>
        )}
        {mapa ? (
          <a target="_blank" rel="noopener" href={mapa}>
            Abrir en Google Maps ↗
          </a>
        ) : (
          <span className="pending-badge">Sin pin ni distancia hasta confirmar la sede</span>
        )}
      </div>
    </section>
  )
}

function Dato({ nombre, valor }: { nombre: string; valor: string }) {
  return (
    <div>
      <dt>{nombre}:</dt> <dd>{valor}</dd>
    </div>
  )
}
