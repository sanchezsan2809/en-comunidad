import { useState } from 'react'
import { type Cambio, type Historial, pedir } from '../api/cliente'
import { mensajeDe, useSesion } from '../sesion'
import {
  NOMBRE_DE_ESTADO,
  NOMBRE_DE_ROL,
  nombreDeLoQueCambio,
  textoDeDia,
  textoDeValor,
} from '../textos'
import { TextoDeFuente } from './DatosDeLaFicha'
import { Renglon } from './Renglon'

/** Para quienes revisan. Se pide al abrirlo. */
export function HistorialDeLaFicha({ institucion }: { institucion: string }) {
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
      setHistorial(await conCuenta(() => pedir('/api/v1/instituciones/{id}/historial', { ruta: { id: institucion } })))
    } catch (e) {
      setAbierto(false)
      setError(mensajeDe(e))
    }
  }

  return (
    <section className="historial" aria-label="Historial">
      <button type="button" className="save-effector" aria-expanded={abierto} onClick={() => void abrir()}>
        Historial de cambios
      </button>
      {error && (
        <p className="aviso" role="alert">
          {error}
        </p>
      )}
      {abierto && !historial && <p>Cargando el historial…</p>}
      {abierto && historial && (
        <ul>
          {historial.cambios.map((c) => (
            <Item key={c.id} cambio={c} />
          ))}
          {historial.cargaInicial && (
            <li>
              <strong>Carga inicial del directorio</strong>
              <p className="small">Los datos que no figuran acá vienen de esa carga, que no registra quién los informó.</p>
            </li>
          )}
        </ul>
      )}
    </section>
  )
}

function Item({ cambio: c }: { cambio: Cambio }) {
  const que = { atributo: c.que }
  return (
    <li>
      <strong>{nombreDeLoQueCambio(c.que)}</strong>
      <span className="result-meta">{textoDeDia(c.fecha)}</span>
      <dl className="facts">
        {c.valorAnterior && <Renglon nombre="Antes" valor={textoDeValor(que, c.valorAnterior)} />}
        <Renglon nombre="Después" valor={
            c.valorNuevo
              ? textoDeValor(que, c.valorNuevo)
              : c.que === 'COBERTURA'
                ? 'Dejó de cumplir esa función'
                : 'Descartado: no funciona'
          } />
        {c.valorNuevo && <Renglon nombre="Vigencia" valor={NOMBRE_DE_ESTADO[c.vigencia]} />}
        <div>
          <dt>Fuente:</dt>{' '}
          <dd>
            <TextoDeFuente fuente={c.fuente} />
          </dd>
        </div>
        <Renglon nombre="Propuso" valor={c.autor} />
        <Renglon
          nombre="Aprobó"
          valor={`${c.revisor} (${NOMBRE_DE_ROL[c.rolDelRevisor].toLowerCase()})${c.autor === c.revisor ? ' · la misma persona, que representa a la institución' : ''}`}
        />
      </dl>
    </li>
  )
}
