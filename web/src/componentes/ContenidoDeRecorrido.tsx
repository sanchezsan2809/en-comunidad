import { useEffect, useState } from 'react'
import { type DetalleDeVersion, type DiferenciasDeRecorrido, fueCancelada, type PasoDeVersion, pedir } from '../api/cliente'
import { mensajeDe, useSesion } from '../sesion'
import { NOMBRE_DE_DIFERENCIA, textosDeCondicion } from '../textos'
import { TextoDeFuente } from './DatosDeLaFicha'

/** Una versión entera, para leer. Los títulos empiezan en el nivel 3. */
export function ContenidoDeRecorrido({ fuente, pasos, cuidados }: Pick<DetalleDeVersion, 'fuente' | 'pasos' | 'cuidados'>) {
  return (
    <div className="contenido-de-version">
      <h3>Fuente</h3>
      <p>
        <TextoDeFuente fuente={fuente} />
      </p>
      <h3>Pasos</h3>
      <ol>
        {pasos.map((p) => (
          <li key={p.clave}>
            <TextoDelPaso paso={p} />
          </li>
        ))}
      </ol>
      <h3>Cuidados</h3>
      {cuidados.length === 0 && <p>Ninguno.</p>}
      <Cuidados cuidados={cuidados} />
    </div>
  )
}

function TextoDelPaso({ paso: { accion, pagina, condicion, destino, tenerAMano } }: { paso: PasoDeVersion }) {
  return (
    <>
      <p>
        {accion} <span className="pagina">p. {pagina}</span>
      </p>
      {textosDeCondicion(condicion).map((texto) => (
        <p key={texto} className="small">
          {texto}
        </p>
      ))}
      {destino && <p className="small">Recurrir a: {destino.nombre}</p>}
      {tenerAMano.length > 0 && <p className="small">Tener a mano: {tenerAMano.join(' · ')}</p>}
    </>
  )
}

function Cuidados({ cuidados }: { cuidados: DetalleDeVersion['cuidados'] }) {
  return (
    <ul>
      {cuidados.map((c, i) => (
        // Dos pueden decir lo mismo.
        <li key={i}>
          {c.texto} <span className="pagina">p. {c.pagina}</span>
        </li>
      ))}
    </ul>
  )
}

/** Qué cambió de la versión `con` a la versión `id`. */
export function Comparacion({ id, con }: { id: string; con: string }) {
  const { conCuenta } = useSesion()
  const [respuesta, setRespuesta] = useState<{ de: string; diferencias: DiferenciasDeRecorrido | null; error: string } | null>(null)
  const [intento, setIntento] = useState(0)
  const de = `${id} ${con} ${String(intento)}`

  useEffect(() => {
    const control = new AbortController()
    conCuenta(() =>
      pedir('/api/v1/recorridos/versiones/{id}/diferencias', { ruta: { id }, consulta: { con }, senal: control.signal }),
    ).then(
      (diferencias) => {
        setRespuesta({ de, diferencias, error: '' })
      },
      (e: unknown) => {
        if (!fueCancelada(e)) {
          setRespuesta({ de, diferencias: null, error: mensajeDe(e) })
        }
      },
    )
    return () => {
      control.abort()
    }
  }, [id, con, de, conCuenta])

  const actual = respuesta?.de === de ? respuesta : null
  if (!actual) {
    return <p role="status">Comparando…</p>
  }
  if (!actual.diferencias) {
    return (
      <div className="aviso" role="alert">
        <p>{actual.error}</p>
        <button
          type="button"
          className="save-effector"
          onClick={() => {
            setIntento((n) => n + 1)
          }}
        >
          Volver a comparar
        </button>
      </div>
    )
  }
  const { fuente, pasos, cuidadosNuevos, cuidadosQuitados } = actual.diferencias
  if (!fuente && pasos.length + cuidadosNuevos.length + cuidadosQuitados.length === 0) {
    return <p role="status">No hay diferencias.</p>
  }
  return (
    <div className="diferencias">
      {fuente && (
        <section>
          <h4>Cambió la fuente</h4>
          <div className="comparacion">
            <div>
              <h5>Antes</h5>
              <p>
                <TextoDeFuente fuente={fuente.antes} />
              </p>
            </div>
            <div>
              <h5>Después</h5>
              <p>
                <TextoDeFuente fuente={fuente.despues} />
              </p>
            </div>
          </div>
        </section>
      )}
      {pasos.map(({ que, antes, despues }) => (
        <section key={(despues ?? antes)?.clave}>
          <h4>
            Paso {(despues ?? antes)?.orden}: {que.map((q) => NOMBRE_DE_DIFERENCIA[q].toLowerCase()).join(' y ')}
            {que.includes('MOVIDO') && antes && ` (era el ${String(antes.orden)})`}
          </h4>
          <div className="comparacion">
            {antes && !(que.length === 1 && que[0] === 'MOVIDO') && (
              <div>
                <h5>Antes</h5>
                <TextoDelPaso paso={antes} />
              </div>
            )}
            {despues && (
              <div>
                <h5>{antes && que.includes('CAMBIADO') ? 'Después' : 'Dice'}</h5>
                <TextoDelPaso paso={despues} />
              </div>
            )}
          </div>
        </section>
      ))}
      {cuidadosQuitados.length > 0 && (
        <section>
          <h4>Cuidados que se quitaron</h4>
          <Cuidados cuidados={cuidadosQuitados} />
        </section>
      )}
      {cuidadosNuevos.length > 0 && (
        <section>
          <h4>Cuidados nuevos</h4>
          <Cuidados cuidados={cuidadosNuevos} />
        </section>
      )}
    </div>
  )
}
