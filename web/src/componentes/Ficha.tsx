import { useEffect, useRef } from 'react'
import type { Catalogos, Institucion } from '../api/cliente'
import { llevarA } from '../desplazar'
import { enlaceAlMapa, textoDeDireccion, textoDeGestion, textoDelPunto } from '../textos'
import { useFicha } from '../useFicha'
import { Color } from './Color'
import { DatosDeLaFicha } from './DatosDeLaFicha'
import { SinGuardar } from './MiRed'

interface Props {
  institucion: Institucion
  catalogos: Catalogos | null
  esOrigen: boolean
  enMiRed: boolean
  /** `false` si el navegador no deja guardar la selección. */
  persiste: boolean
  alCambiarMiRed: (institucion: Institucion) => void
  alCerrar: () => void
  alUsarComoOrigen: (institucion: Institucion) => void
}

/** Abre con los datos que ya trajo el listado y completa el resto con otra consulta. */
export function Ficha(props: Props) {
  const { institucion, catalogos, esOrigen, enMiRed, persiste, alCambiarMiRed, alCerrar, alUsarComoOrigen } = props
  const seccion = useRef<HTMLElement>(null)
  const { ficha, cargando, reintentar } = useFicha(institucion.id)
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
        <button
          type="button"
          className="save-effector"
          onClick={() => {
            alCambiarMiRed(institucion)
          }}
        >
          {enMiRed ? 'Quitar de mi red' : 'Agregar a mi red'}
        </button>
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
      {enMiRed && !persiste && <SinGuardar />}
      <p className="solo-lectores" role="status">
        {ficha && 'Contactos y fuentes cargados'}
      </p>
      {cargando && <p>Cargando contactos y fuentes…</p>}
      {ficha && <DatosDeLaFicha ficha={ficha} />}
      {!cargando && !ficha && (
        <div className="aviso" role="alert">
          <p>
            <strong>No pudimos cargar los contactos ni las fuentes de esta institución.</strong>
          </p>
          <button
            type="button"
            className="save-effector"
            onClick={() => {
              reintentar()
              // El botón desaparece: sin esto, el foco se pierde.
              seccion.current?.focus({ preventScroll: true })
            }}
          >
            Volver a intentar
          </button>
        </div>
      )}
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
