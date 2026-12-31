import { useRef, useState } from 'react'
import type { Acuerdo, Institucion } from '../api/cliente'
import { useAcuerdos } from '../useAcuerdos'
import { FormularioDeAcuerdo } from './FormularioDeAcuerdo'
import { UnAcuerdo } from './UnAcuerdo'

const GRUPOS: { titulo: string; situaciones: Acuerdo['situacion'][] }[] = [
  { titulo: 'Esperan conformidad', situaciones: ['EN_CONFIRMACION'] },
  { titulo: 'Vigentes', situaciones: ['VIGENTE', 'POR_VENCER'] },
  { titulo: 'Terminados', situaciones: ['VENCIDO', 'DE_BAJA', 'RECHAZADO'] },
]

/** Con quién trabaja la institución (RF-35). Sin cuenta no se muestra ni se pide nada. */
export function AcuerdosDeLaFicha({ institucion }: { institucion: Institucion }) {
  const { conAcceso, acuerdos, error, recargar, actualizar } = useAcuerdos(institucion.id)
  const [cargando, setCargando] = useState(false)
  const [aviso, setAviso] = useState('')
  const [conflicto, setConflicto] = useState('')
  const titulo = useRef<HTMLHeadingElement>(null)

  if (!conAcceso) {
    return null
  }

  const alCambiar = (acuerdo: Acuerdo, mensaje: string) => {
    actualizar(acuerdo)
    setAviso(mensaje)
    setConflicto('')
    // El formulario se cierra: sin esto, el foco se pierde.
    titulo.current?.focus()
  }

  const alEnvejecer = (mensaje: string) => {
    setAviso('')
    setConflicto(mensaje)
    titulo.current?.focus()
    recargar()
  }

  return (
    <section className="acuerdos" aria-labelledby="titulo-de-acuerdos">
      <h4 id="titulo-de-acuerdos" ref={titulo} tabIndex={-1}>
        Acuerdos
      </h4>
      <p className="small">Registra un acuerdo de trabajo. No reemplaza un convenio firmado.</p>
      <p role="status">{aviso}</p>
      {conflicto && (
        <p className="aviso" role="alert">
          {conflicto}
        </p>
      )}
      {error && (
        <div className="aviso" role="alert">
          <p>No pudimos cargar los acuerdos. {error}</p>
          <button type="button" className="save-effector" onClick={recargar}>
            Volver a intentar
          </button>
        </div>
      )}
      {!acuerdos && !error && <p>Cargando los acuerdos…</p>}
      {acuerdos?.acuerdos.length === 0 && <p>No hay acuerdos registrados.</p>}
      {acuerdos?.puedeCargar && (
        <button
          type="button"
          className="save-effector"
          aria-expanded={cargando}
          onClick={() => {
            setCargando(!cargando)
          }}
        >
          Cargar un acuerdo
        </button>
      )}
      {acuerdos?.puedeCargar && cargando && (
        <FormularioDeAcuerdo
          institucion={institucion}
          alCargar={(acuerdo) => {
            setCargando(false)
            alCambiar(acuerdo, 'Cargaste el acuerdo. Va a estar vigente cuando lo acepten las dos instituciones.')
          }}
        />
      )}
      {GRUPOS.map(({ titulo: grupo, situaciones }) => {
        const suyos = acuerdos?.acuerdos.filter((a) => situaciones.includes(a.situacion)) ?? []
        return (
          suyos.length > 0 && (
            <div key={grupo}>
              <h5>{grupo}</h5>
              <ul>
                {suyos.map((a) => (
                  <UnAcuerdo key={a.id} acuerdo={a} desde={institucion.id} alCambiar={alCambiar} alEnvejecer={alEnvejecer} />
                ))}
              </ul>
            </div>
          )
        )
      })}
    </section>
  )
}
