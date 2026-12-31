import { useId, useState } from 'react'
import type { Acuerdo, ParteDeAcuerdo, VersionDeAcuerdo } from '../api/cliente'
import {
  NOMBRE_DE_ESTADO_DE_VERSION,
  NOMBRE_DE_SITUACION_DE_ACUERDO,
  textoDeConformidad,
  textoDeConstancia,
  textoDeDia,
  textoDeFecha,
} from '../textos'
import { type Accion, CambioDeAcuerdo } from './CambioDeAcuerdo'
import { HistorialDeAcuerdo } from './HistorialDeAcuerdo'
import { Renglon } from './Renglon'

interface Props {
  acuerdo: Acuerdo
  /** La institución de la ficha en la que se ve. */
  desde: string
  alCambiar: (acuerdo: Acuerdo, mensaje: string) => void
  /** Otra persona lo cambió: lo que se ve quedó viejo. */
  alEnvejecer: (mensaje: string) => void
}

/** Un acuerdo y lo que esta cuenta puede hacer con él. Lo que puede lo dice la API, que lo vuelve a comprobar. */
export function UnAcuerdo({ acuerdo, desde, alCambiar, alEnvejecer }: Props) {
  const { partes, vigente, pendiente, anteriores } = acuerdo
  const [abierta, setAbierta] = useState<string | null>(null)
  const id = useId()
  const otra = partes.find((p) => p.institucion.id !== desde)?.institucion.nombre ?? ''
  const acciones = accionesDe(acuerdo)
  const elegida = acciones.find((a) => a.nombre === abierta)

  return (
    <li>
      <h6>Con {otra}</h6>
      <span className={`vigencia ${acuerdo.situacion === 'VIGENTE' ? 'confirmado' : ''}`}>
        {NOMBRE_DE_SITUACION_DE_ACUERDO[acuerdo.situacion]}
      </span>
      {acuerdo.baja && <span className="result-meta">Se dio de baja el {textoDeDia(acuerdo.baja)}</span>}
      {acuerdo.borrado && <p>Se borró lo que decía, porque tenía datos de una persona.</p>}
      {vigente && <Version version={vigente} partes={partes} />}
      {pendiente && (
        <>
          {vigente && <p className="pending-badge">Hay un cambio que espera conformidad. Hasta entonces vale lo de arriba.</p>}
          <Version version={pendiente} partes={partes} />
        </>
      )}
      {!acuerdo.borrado && (
        <dl className="facts">
          {partes.map(({ institucion, contacto }) => (
            <Renglon
              key={institucion.id}
              nombre={`Contacto en ${institucion.nombre}`}
              valor={contacto ? `${contacto.cargo} · ${contacto.via}` : ''}
            />
          ))}
        </dl>
      )}
      {acciones.length > 0 && (
        <div className="popup-actions">
          {acciones.map((accion) => (
            <button
              key={accion.nombre}
              type="button"
              className="save-effector"
              aria-expanded={abierta === accion.nombre}
              aria-controls={id}
              aria-label={`${accion.nombre} (acuerdo con ${otra})`}
              onClick={() => {
                setAbierta(abierta === accion.nombre ? null : accion.nombre)
              }}
            >
              {accion.nombre}
            </button>
          ))}
        </div>
      )}
      <div id={id}>
        {elegida && (
          <CambioDeAcuerdo
            key={elegida.nombre}
            acuerdo={acuerdo}
            accion={elegida}
            alCambiar={(nuevo, mensaje) => {
              setAbierta(null)
              alCambiar(nuevo, mensaje)
            }}
            alEnvejecer={alEnvejecer}
          />
        )}
      </div>
      {anteriores.length > 0 && (
        <details>
          <summary>Versiones anteriores ({anteriores.length})</summary>
          {anteriores.map((v) => (
            <Version key={v.numero} version={v} partes={partes} />
          ))}
        </details>
      )}
      {acuerdo.veHistorial && <HistorialDeAcuerdo key={huella(acuerdo)} acuerdo={acuerdo} otra={otra} />}
    </li>
  )
}

/** Cambia con cada cambio del acuerdo, para no dejar a la vista un historial viejo. */
const huella = (a: Acuerdo) => JSON.stringify([a.partes, a.vigente, a.pendiente, a.anteriores.length, a.baja, a.borrado])

function Version({ version: v, partes }: { version: VersionDeAcuerdo; partes: ParteDeAcuerdo[] }) {
  return (
    <dl className="facts">
      {v.estado !== 'VIGENTE' && <Renglon nombre={`Versión ${String(v.numero)}`} valor={NOMBRE_DE_ESTADO_DE_VERSION[v.estado]} />}
      {v.proposito && <Renglon nombre="Propósito" valor={v.proposito} />}
      <Renglon nombre={v.vencida ? 'Venció' : 'Vence'} valor={v.vencimiento ? textoDeFecha(v.vencimiento) : 'No tiene vencimiento'} />
      {partes.map(({ institucion }) => {
        const conformidad = v.conformidades.find((c) => c.institucion === institucion.id)
        return (
          <div key={institucion.id}>
            <dt>{institucion.nombre}:</dt>{' '}
            <dd>
              {textoDeConformidad(conformidad)}
              {conformidad?.constancia && <span className="respaldo">{textoDeConstancia(conformidad.constancia)}</span>}
            </dd>
          </div>
        )
      })}
    </dl>
  )
}

function accionesDe(a: Acuerdo): Accion[] {
  const aceptable = a.pendiente ?? a.vigente
  const acciones: Accion[] = []
  for (const { institucion, acepta, decide } of a.partes) {
    // Con cuenta es la propia institución. Por constancia puede ser cualquiera de las dos, y hay que decir cuál.
    const nombrar = (propia: string, ajena: string) => (forma: 'CUENTA' | 'CONSTANCIA') =>
      forma === 'CUENTA' ? propia : `${ajena} de ${institucion.nombre}`
    if (acepta && aceptable) {
      const ratifica = aceptable.conformidades.some((c) => c.institucion === institucion.id)
      acciones.push({
        que: 'ACEPTAR',
        institucion,
        forma: acepta,
        version: aceptable.numero,
        nombre: nombrar(ratifica ? 'Ratificar la constancia' : 'Aceptar', 'Registrar la conformidad')(acepta),
      })
    }
    if (decide && a.pendiente) {
      acciones.push({
        que: 'RECHAZAR',
        institucion,
        forma: decide,
        version: a.pendiente.numero,
        nombre: nombrar('Rechazar', 'Registrar el rechazo')(decide),
      })
    }
    if (decide) {
      acciones.push(
        { que: 'CONTACTO', institucion, forma: decide, nombre: nombrar('Cambiar el contacto', 'Cambiar el contacto')(decide) },
        { que: 'BAJA', institucion, forma: decide, nombre: nombrar('Dar de baja', 'Registrar la baja')(decide) },
      )
    }
  }
  if (a.puedeProponer) {
    acciones.push({ que: 'PROPONER', nombre: 'Proponer un cambio o renovar' })
  }
  if (a.puedeBorrarTextos) {
    acciones.push({ que: 'BORRAR', nombre: 'Borrar los textos' })
  }
  return acciones
}
