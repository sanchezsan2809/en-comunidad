import { useEffect, useId, useRef, useState } from 'react'
import { type Acuerdo, type Organismo, pedir, type Resolucion } from '../api/cliente'
import { mensajeDe } from '../sesion'
import { textoDeDireccion, textoDeFecha, textoDeResolucion, textoDeVigencia } from '../textos'
import { useFicha } from '../useFicha'
import { Buscador } from './Buscador'
import { DatosDeLaFicha } from './DatosDeLaFicha'
import type { Tema } from './FormularioDePropuesta'
import { Renglon } from './Renglon'

interface Props {
  resolucion: Resolucion
  localidad: string
  escuela: string
  acuerdos: Acuerdo[]
  alProponer: (tema: Tema) => void
  alReconsultar: () => void
}

/** A quién recurrir en un paso, y con qué certeza (RF-33). */
export function OrganismosDelPaso({ resolucion, localidad, escuela, acuerdos, alProponer, alReconsultar }: Props) {
  return (
    <div className="organismos">
      <p className={resolucion.resultado === 'EN_LA_LOCALIDAD' ? undefined : 'advertencia'}>
        {textoDeResolucion(resolucion, localidad)}
      </p>
      {resolucion.organismos.length > 0 && (
        <ul>
          {resolucion.organismos.map((o, n) => (
            <UnOrganismo key={`${o.institucion.id} ${String(n)}`} organismo={o} acuerdos={vigentesCon(o.institucion.id, escuela, acuerdos)} />
          ))}
        </ul>
      )}
      {resolucion.resultado === 'FALTA_CARGAR' && (
        <FaltaCargar funcion={resolucion.funcion} alProponer={alProponer} alReconsultar={alReconsultar} />
      )}
    </div>
  )
}

/** La escuela puede ser también el organismo: con ella misma no hay acuerdo. */
const vigentesCon = (organismo: string, escuela: string, acuerdos: Acuerdo[]) =>
  organismo === escuela
    ? []
    : acuerdos.filter(
        ({ situacion, partes }) =>
          (situacion === 'VIGENTE' || situacion === 'POR_VENCER') && partes.some((p) => p.institucion.id === organismo),
      )

function UnOrganismo({ organismo: { institucion, cobertura }, acuerdos }: { organismo: Organismo; acuerdos: Acuerdo[] }) {
  const [abierto, setAbierto] = useState(false)
  const id = useId()
  return (
    <li>
      <strong>{institucion.nombre}</strong>{' '}
      <span className={`vigencia ${cobertura.vigencia.estado.toLowerCase()}`}>{textoDeVigencia(cobertura.vigencia)}</span>
      <span className="result-meta">
        {institucion.localidad} · {textoDeDireccion(institucion)}
      </span>
      {acuerdos.map((a) => (
        <AcuerdoVigente key={a.id} acuerdo={a} />
      ))}
      <button
        type="button"
        className="save-effector"
        aria-expanded={abierto}
        aria-controls={id}
        aria-label={`${abierto ? 'Ocultar' : 'Ver'} contacto de ${institucion.nombre}`}
        onClick={() => {
          setAbierto(!abierto)
        }}
      >
        {abierto ? 'Ocultar contacto' : 'Ver contacto'}
      </button>
      <div id={id}>{abierto && <Contacto institucion={institucion.id} />}</div>
    </li>
  )
}

function AcuerdoVigente({ acuerdo: { vigente, partes, situacion } }: { acuerdo: Acuerdo }) {
  return (
    <div className="con-acuerdo">
      <strong>Tu escuela tiene un acuerdo vigente</strong>
      {situacion === 'POR_VENCER' && vigente?.vencimiento && ` · vence el ${textoDeFecha(vigente.vencimiento)}`}
      <dl className="facts">
        {vigente?.proposito && <Renglon nombre="Propósito" valor={vigente.proposito} />}
        {partes.map(
          ({ institucion, contacto }) =>
            contacto && (
              <Renglon key={institucion.id} nombre={institucion.nombre} valor={`${contacto.cargo} · ${contacto.via}`} />
            ),
        )}
      </dl>
    </div>
  )
}

function Contacto({ institucion }: { institucion: string }) {
  const { ficha, cargando, reintentar } = useFicha(institucion)
  if (ficha) {
    return <DatosDeLaFicha ficha={ficha} resumida />
  }
  return cargando ? (
    <p role="status">Cargando contactos…</p>
  ) : (
    <div className="aviso" role="alert">
      <p>No pudimos cargar los contactos.</p>
      <button type="button" className="save-effector" onClick={reintentar}>
        Volver a intentar
      </button>
    </div>
  )
}

/** La propuesta dice qué función cumple una institución. No dice desde qué escuela ni por qué se buscó. */
function FaltaCargar({ funcion, alProponer, alReconsultar }: Pick<Props, 'alProponer' | 'alReconsultar'> & Pick<Resolucion, 'funcion'>) {
  const [buscando, setBuscando] = useState(false)
  const [error, setError] = useState('')
  const pedido = useRef<AbortController>(null)

  // Si se sale de la pantalla antes de la respuesta, el formulario no se abre encima de otra.
  useEffect(() => () => pedido.current?.abort(), [])

  const proponerPara = async (id: string) => {
    pedido.current?.abort()
    const control = new AbortController()
    pedido.current = control
    setError('')
    try {
      const ficha = await pedir('/api/v1/instituciones/{id}', { ruta: { id }, senal: control.signal })
      if (!control.signal.aborted) {
        alProponer({ clase: 'COBERTURA', ficha, funcion: funcion.codigo })
      }
    } catch (e) {
      if (!control.signal.aborted) {
        setError(mensajeDe(e))
      }
    }
  }

  return (
    <>
      <div className="popup-actions">
        <button
          type="button"
          className="save-effector"
          aria-expanded={buscando}
          aria-label={`Proponer quién la cumple: ${funcion.nombre}`}
          onClick={() => {
            setBuscando(!buscando)
          }}
        >
          Proponer quién la cumple
        </button>
        <button type="button" className="save-effector" onClick={alReconsultar}>
          Volver a consultar
        </button>
      </div>
      {buscando && (
        <div className="con-sugerencias">
          <Buscador
            etiqueta={`Institución que cumple la función ${funcion.nombre}`}
            inicial=""
            alElegir={({ id }) => {
              void proponerPara(id)
            }}
          />
          {error && <p role="alert">{error}</p>}
          <button
            type="button"
            className="save-effector"
            onClick={() => {
              alProponer({ clase: 'ALTA', funcion: funcion.codigo })
            }}
          >
            No está en el directorio
          </button>
        </div>
      )}
    </>
  )
}
