import { type ReactNode, useId } from 'react'
import type { Catalogos, Institucion } from '../api/cliente'
import type { Busqueda } from '../busqueda'
import { plural } from '../textos'

interface Props {
  busqueda: Busqueda
  origen: Institucion | null
  catalogos: Catalogos | null
  alCambiar: (cambios: Busqueda) => void
}

/** Alcance y filtros. Los valores posibles vienen de la API. */
export function Filtros({ busqueda, origen, catalogos, alCambiar }: Props) {
  const ayuda = useId()
  const sinPunto = origen !== null && origen.punto === null
  const radio = busqueda.alcance === 'radio'
  const masFiltros = [busqueda.recursero, busqueda.conPunto].filter(Boolean).length

  return (
    <>
      <fieldset>
        <legend>Alcance de la búsqueda</legend>
        <div className="scope">
          <label>
            <input
              type="radio"
              name="alcance"
              checked={!radio}
              onChange={() => {
                alCambiar({ alcance: undefined })
              }}
            />
            <span>Misma localidad</span>
          </label>
          <label>
            <input
              type="radio"
              name="alcance"
              checked={radio}
              disabled={sinPunto}
              aria-describedby={ayuda}
              onChange={() => {
                alCambiar({ alcance: 'radio' })
              }}
            />
            <span>Ampliar a 5 km</span>
          </label>
        </div>
      </fieldset>
      <div className="field-row">
        <Selector
          etiqueta="Localidad"
          valor={origen?.localidad ?? busqueda.localidad}
          deshabilitado={origen !== null && radio}
          // Otra localidad es otra búsqueda: la institución de partida deja de tener sentido.
          alCambiar={(localidad) => {
            alCambiar({ localidad, origen: undefined })
          }}
        >
          <option value="">Todas las localidades</option>
          {catalogos?.localidades.map((l) => <option key={l}>{l}</option>)}
        </Selector>
        <Selector
          etiqueta="Tipo de efector"
          valor={busqueda.tipo}
          alCambiar={(tipo) => {
            alCambiar({ tipo })
          }}
        >
          <option value="">Todos los tipos</option>
          {catalogos?.tipos.map((t) => <option key={t}>{t}</option>)}
        </Selector>
      </div>
      <Selector
        etiqueta="¿Qué necesitás articular?"
        valor={busqueda.necesidad}
        alCambiar={(necesidad) => {
          alCambiar({ necesidad })
        }}
      >
        <option value="">Todas las necesidades</option>
        {catalogos?.necesidades.map((n) => (
          <option key={n.codigo} value={n.codigo}>
            {n.nombre}
          </option>
        ))}
      </Selector>
      <p className="small">
        Las temáticas orientan la búsqueda; confirmá la prestación y las condiciones con cada institución.
      </p>
      <details className="more-filters">
        <summary>Más filtros{masFiltros > 0 && ` · ${plural(masFiltros, 'activo', 'activos')}`}</summary>
        <Selector
          etiqueta="Red territorial de origen"
          valor={busqueda.recursero}
          alCambiar={(recursero) => {
            alCambiar({ recursero })
          }}
        >
          <option value="">Todas las instituciones</option>
          {catalogos?.recurseros.map((r) => (
            <option key={r.clave} value={r.clave}>
              {r.nombre} — recursero {r.anio ?? 'institucional'}
            </option>
          ))}
        </Selector>
        <p className="small">
          Cada recursero reúne instituciones y servicios de articulación de su zona; las sedes externas conservan su
          localidad. Villa Rosa: documento de 2024. Derqui: fecha de actualización no informada. Confirmá vigencia en
          cada ficha.
        </p>
        <Selector
          etiqueta="Estado del punto"
          valor={busqueda.conPunto}
          alCambiar={(conPunto) => {
            alCambiar({ conPunto })
          }}
        >
          <option value="">Todos los registros</option>
          <option value="true">Con punto publicado</option>
          <option value="false">Coordenadas pendientes</option>
        </Selector>
      </details>
      <p id={ayuda} className="small">
        {textoDeAyuda(origen, radio)}
      </p>
    </>
  )
}

interface PropsDelSelector {
  etiqueta: string
  valor: string | undefined
  deshabilitado?: boolean
  alCambiar: (valor: string | undefined) => void
  children: ReactNode
}

function Selector({ etiqueta, valor, deshabilitado = false, alCambiar, children }: PropsDelSelector) {
  const id = useId()
  return (
    <div>
      <label htmlFor={id}>{etiqueta}</label>
      <select
        id={id}
        value={valor ?? ''}
        disabled={deshabilitado}
        onChange={(e) => {
          alCambiar(e.target.value || undefined)
        }}
      >
        {children}
      </select>
    </div>
  )
}

function textoDeAyuda(origen: Institucion | null, radio: boolean): string {
  if (origen === null) {
    return radio
      ? 'Elegí una institución para calcular los 5 km.'
      : 'Seleccioná una institución o explorá una localidad.'
  }
  if (origen.punto === null) {
    return 'Se muestran los efectores de la localidad informada. Los 5 km requieren confirmar la sede.'
  }
  return radio
    ? 'Efectores hasta 5 km; los referentes permanecen visibles fuera del radio.'
    : `Efectores de ${origen.localidad}; los referentes se muestran también fuera de la localidad.`
}
