import { useState } from 'react'
import { type Acuerdo, type HistorialDeAcuerdo as Historial, pedir } from '../api/cliente'
import { mensajeDe, useSesion } from '../sesion'
import { NOMBRE_DE_CAMBIO_DE_ACUERDO, textoDeConstancia, textoDeDia } from '../textos'

/** Qué pasó, quién y cuándo, sin lo que decían los textos. Se pide al abrirlo. */
export function HistorialDeAcuerdo({ acuerdo, otra }: { acuerdo: Acuerdo; otra: string }) {
  const { conCuenta } = useSesion()
  const [historial, setHistorial] = useState<Historial | null>(null)
  const [abierto, setAbierto] = useState(false)
  const [error, setError] = useState('')

  const abrir = async () => {
    setAbierto(!abierto)
    if (abierto) {
      return
    }
    setError('')
    try {
      setHistorial(await conCuenta(() => pedir('/api/v1/acuerdos/{id}/historial', { ruta: { id: acuerdo.id } })))
    } catch (e) {
      setAbierto(false)
      setError(mensajeDe(e))
    }
  }

  return (
    <div className="historial">
      <button
        type="button"
        className="save-effector"
        aria-expanded={abierto}
        aria-label={`Historial (acuerdo con ${otra})`}
        onClick={() => void abrir()}
      >
        Historial
      </button>
      {error && (
        <p className="aviso" role="alert">
          {error}
        </p>
      )}
      {abierto && !historial && <p>Cargando el historial…</p>}
      {abierto && historial && (
        <ul>
          {historial.cambios.map((c) => {
            const parte = acuerdo.partes.find((p) => p.institucion.id === c.institucion)?.institucion.nombre
            return (
              <li key={c.id}>
                <strong>
                  {NOMBRE_DE_CAMBIO_DE_ACUERDO[c.que]}
                  {c.version !== null && ` (versión ${String(c.version)})`}
                </strong>
                <span className="result-meta">
                  {textoDeDia(c.fecha)}
                  {parte && ` · en nombre de ${parte}`}
                </span>
                {c.constancia && <span className="respaldo">{textoDeConstancia(c.constancia)}</span>}
                {c.usuario && <span className="respaldo">Lo registró {c.usuario}</span>}
              </li>
            )
          })}
        </ul>
      )}
    </div>
  )
}
