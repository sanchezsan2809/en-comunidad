import { useId, useState } from 'react'
import type { Catalogos, Relevamiento as Datos } from '../api/cliente'
import { NOMBRE_DE_COBERTURA, plural, textoDeTerritorio } from '../textos'
import { useRelevamiento } from '../useRelevamiento'

interface Props {
  catalogos: Catalogos
  /** La de la búsqueda, hasta que se elija otra acá. Vacía para todo Pilar. */
  buscada: string
  alProponer: (localidad: string) => void
}

/** Cuenta lo cargado, no lo que existe: por eso lo aclara antes que los números. */
export function Relevamiento({ catalogos, buscada, alProponer }: Props) {
  const [abierto, setAbierto] = useState(false)
  const [elegida, setElegida] = useState<string | null>(null)
  const localidad = elegida ?? buscada
  const { relevamiento, error, reintentar } = useRelevamiento(localidad, abierto)
  const id = useId()

  return (
    <section className="coverage-section" aria-label="Qué falta relevar">
      <details
        onToggle={(e) => {
          setAbierto(e.currentTarget.open)
        }}
      >
        <summary>Qué falta relevar</summary>
        {abierto && (
          <>
            <label htmlFor={id}>Revisar una localidad</label>
            <select
              id={id}
              value={localidad}
              onChange={(e) => {
                setElegida(e.target.value)
              }}
            >
              <option value="">Todo Pilar</option>
              {catalogos.localidades.map((l) => (
                <option key={l}>{l}</option>
              ))}
            </select>
            <p className="small">
              Un cero significa que falta cargar información, no que el servicio no exista. El relevamiento sigue abierto.
            </p>
            {error ? (
              <div role="alert">
                <p>{error}</p>
                <button type="button" className="save-effector" onClick={reintentar}>
                  Reintentar
                </button>
              </div>
            ) : relevamiento ? (
              <Contenido datos={relevamiento} catalogos={catalogos} />
            ) : (
              <p className="small" role="status">
                Contando…
              </p>
            )}
            <button
              type="button"
              className="save-effector"
              onClick={() => {
                alProponer(localidad)
              }}
            >
              Proponer una institución
            </button>
          </>
        )}
      </details>
    </section>
  )
}

function Contenido({ datos, catalogos }: { datos: Datos; catalogos: Catalogos }) {
  return (
    <>
      <p role="status">
        {plural(datos.fichas, 'ficha', 'fichas')} · {datos.sinCoordenadas} con coordenadas pendientes
      </p>
      <h3>Por temática</h3>
      <ul className="conteos">
        {datos.necesidades.map(({ necesidad, fichas }) => (
          <li key={necesidad}>
            {catalogos.necesidades.find((n) => n.codigo === necesidad)?.nombre ?? necesidad}: <strong>{fichas}</strong>
          </li>
        ))}
      </ul>
      <p className="small">Los números se superponen: una institución puede contar en varias temáticas.</p>
      <h3>Funciones en la red</h3>
      <ul className="funciones-relevadas">
        {datos.funciones.map((f) => (
          <Funcion key={f.funcion.codigo} {...f} />
        ))}
      </ul>
    </>
  )
}

function Funcion({ funcion, distrital, estados, instituciones }: Datos['funciones'][number]) {
  return (
    <li>
      <strong>{funcion.nombre}</strong>
      {distrital && <span className="small"> · para todo el partido</span>}
      {agrupar(estados).map(({ estado, respaldo, localidades }) => (
        <p key={`${estado} ${respaldo ?? ''}`}>
          <span className={estado === 'CUBIERTA' ? 'cubierta' : 'pending-badge'}>{NOMBRE_DE_COBERTURA[estado]}</span>
          {estados.length > 1 && ` ${localidades.length === estados.length ? 'En todas las localidades' : localidades.join(', ')}`}
          {respaldo && `. Mientras tanto, se recurre a ${respaldo}.`}
        </p>
      ))}
      {instituciones.length > 0 && (
        <ul>
          {instituciones.map((i) => (
            <li key={i.id}>
              {i.nombre} · {textoDeTerritorio(i.territorio)}
            </li>
          ))}
        </ul>
      )}
    </li>
  )
}

interface Grupo {
  estado: Datos['funciones'][number]['estados'][number]['estado']
  respaldo: string | undefined
  localidades: string[]
}

/** Las localidades que están igual van en un solo renglón: son muchas para repetirlas en cada función. */
function agrupar(estados: Datos['funciones'][number]['estados']): Grupo[] {
  const grupos: Grupo[] = []
  for (const { localidad, estado, respaldo } of estados) {
    let grupo = grupos.find((g) => g.estado === estado && g.respaldo === respaldo?.nombre)
    if (!grupo) {
      grupo = { estado, respaldo: respaldo?.nombre, localidades: [] }
      grupos.push(grupo)
    }
    grupo.localidades.push(...(localidad ? [localidad] : []))
  }
  return grupos
}
