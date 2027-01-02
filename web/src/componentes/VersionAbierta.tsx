import { useCallback, useEffect, useRef, useState } from 'react'
import { type Catalogos, type DetalleDeVersion, enviar, ErrorDeApi, pedir, type VersionDeRecorrido } from '../api/cliente'
import { sePuedeSalir } from '../busqueda'
import { mensajeDe, useSesion } from '../sesion'
import { hoy, NOMBRE_DE_CAMBIO_DE_RECORRIDO, NOMBRE_DE_ESTADO_DE_RECORRIDO, textoDeDia, textoDeFecha } from '../textos'
import { Comparacion, ContenidoDeRecorrido } from './ContenidoDeRecorrido'
import { EditorDeRecorrido } from './EditorDeRecorrido'
import { Campo, Casilla, Formulario, Opciones } from './Formulario'

interface Props {
  id: string
  /** Todas las de la misma situación. */
  hermanas: VersionDeRecorrido[]
  catalogos: Catalogos | null
  alCrear: (nueva: DetalleDeVersion) => void
  /** Cambió cuál está publicada. */
  alPublicar: (mensaje: string) => void
  alCerrar: () => void
}

/** Una versión: si es un borrador se edita y se publica; si no, se lee, se copia y se retira. */
export function VersionAbierta({ id, hermanas, catalogos, alCrear, alPublicar, alCerrar }: Props) {
  const { conCuenta } = useSesion()
  const [detalle, setDetalle] = useState<DetalleDeVersion | null>(null)
  const [cargas, setCargas] = useState(0)
  const [error, setError] = useState('')
  const [pendiente, setPendiente] = useState(false)
  const [haciendo, setHaciendo] = useState<'publicar' | 'retirar' | null>(null)
  const [con, setCon] = useState('')
  const titulo = useRef<HTMLHeadingElement>(null)

  const cargar = useCallback(async () => {
    try {
      setDetalle(await conCuenta(() => pedir('/api/v1/recorridos/versiones/{id}', { ruta: { id } })))
      // El editor arranca de nuevo con lo que llegó.
      setCargas((n) => n + 1)
      setHaciendo(null)
      setError('')
    } catch (e) {
      setError(mensajeDe(e))
    }
  }, [conCuenta, id])

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect -- El estado cambia al llegar la respuesta.
    void cargar()
  }, [cargar])

  const abierta = detalle !== null
  useEffect(() => {
    if (abierta) {
      titulo.current?.focus()
    }
  }, [abierta])

  const cambiar = async (pedido: () => Promise<DetalleDeVersion>, mensaje: string) => {
    setDetalle(await conCuenta(pedido))
    setHaciendo(null)
    alPublicar(mensaje)
    titulo.current?.focus()
  }

  const copiar = async () => {
    try {
      alCrear(await conCuenta(() => enviar('post', '/api/v1/recorridos/versiones', { desde: id })))
    } catch (e) {
      setError(mensajeDe(e))
    }
  }

  const volver = (
    <button
      type="button"
      className="light-button"
      onClick={() => {
        if (sePuedeSalir()) {
          alCerrar()
        }
      }}
    >
      Volver a la lista
    </button>
  )
  const fallo = error && (
    <div className="aviso" role="alert">
      <p>{error}</p>
      {!detalle && (
        <button type="button" className="save-effector" onClick={() => void cargar()}>
          Volver a intentar
        </button>
      )}
    </div>
  )
  if (!detalle) {
    return (
      <>
        {volver}
        {fallo || <p role="status">Abriendo la versión…</p>}
      </>
    )
  }

  const { version, publicada, sePuedePublicar, cambios } = detalle
  const { situacion, validadoPor, validado } = version
  const numero = String(situacion.version)
  const esBorrador = situacion.estado === 'BORRADOR'
  const otras = hermanas.filter((h) => h.id !== id)

  return (
    <section aria-labelledby="titulo-de-version">
      {volver}
      <h2 id="titulo-de-version" ref={titulo} tabIndex={-1}>
        {situacion.nombre}: versión {numero}
      </h2>
      <p>
        <span className="pending-badge">{NOMBRE_DE_ESTADO_DE_RECORRIDO[situacion.estado]}</span>{' '}
        {validadoPor && validado && `La validó: ${validadoPor}, el ${textoDeFecha(validado)}.`}
      </p>
      {fallo}
      {haciendo === 'publicar' ? (
        <Publicar
          detalle={detalle}
          anterior={otras.find((h) => h.id === publicada) ?? null}
          alPublicar={(cuerpo) =>
            cambiar(
              () => enviar('post', '/api/v1/recorridos/versiones/{id}/publicacion', cuerpo, { id }),
              `Publicaste la versión ${numero}. Ya la ve cualquiera, sin cuenta.`,
            )
          }
          alRecargar={() => void cargar()}
          alCancelar={() => {
            setHaciendo(null)
          }}
        />
      ) : (
        <>
          <div className="popup-actions">
            {sePuedePublicar && (
              <button
                type="button"
                className="save-effector"
                aria-disabled={pendiente}
                aria-describedby={pendiente ? 'falta-guardar' : undefined}
                onClick={() => {
                  if (!pendiente) {
                    setHaciendo('publicar')
                  }
                }}
              >
                Revisar y publicar
              </button>
            )}
            {situacion.estado === 'PUBLICADO' && (
              <button
                type="button"
                className="save-effector"
                aria-expanded={haciendo === 'retirar'}
                onClick={() => {
                  setHaciendo(haciendo ? null : 'retirar')
                }}
              >
                Retirar
              </button>
            )}
            {!pendiente && (
              <button type="button" className="save-effector" onClick={() => void copiar()}>
                Crear otra versión a partir de esta
              </button>
            )}
          </div>
          {pendiente && (
            <p className="small" id="falta-guardar">
              Para publicar, guardá antes los cambios.
            </p>
          )}
          {esBorrador && !sePuedePublicar && (
            <p className="small">
              Ya se publicó una versión más nueva: esta no se puede publicar. Para usarla, creá otra a partir de esta.
            </p>
          )}
          {haciendo === 'retirar' && (
            <Formulario
              boton="Retirar la versión publicada"
              alEnviar={() =>
                cambiar(
                  () => enviar('post', '/api/v1/recorridos/versiones/{id}/retiro', undefined, { id }),
                  `Retiraste la versión ${numero}. La situación quedó sin recorrido público.`,
                )
              }
            >
              <p>
                La situación va a quedar sin recorrido público hasta que publiques otra versión. Esta no se puede volver a
                publicar.
              </p>
            </Formulario>
          )}
          {esBorrador ? (
            <EditorDeRecorrido
              key={cargas}
              detalle={detalle}
              catalogos={catalogos}
              alGuardar={setDetalle}
              alCambiar={setPendiente}
              alRecargar={() => void cargar()}
            />
          ) : (
            <>
              <p className="small">Lo que se publicó no cambia. Para corregirlo, creá otra versión.</p>
              <ContenidoDeRecorrido {...detalle} />
            </>
          )}
          {otras.length > 0 && (
            <section className="formulario" aria-label="Comparar">
              <h3>Qué cambió</h3>
              <Opciones
                etiqueta="Comparar con"
                valor={con}
                opciones={otras.map((h) => [
                  h.id,
                  `Versión ${String(h.situacion.version)} (${NOMBRE_DE_ESTADO_DE_RECORRIDO[h.situacion.estado].toLowerCase()})`,
                ])}
                alElegir={setCon}
              />
              {pendiente && con && <p className="small">No incluye lo que todavía no guardaste.</p>}
              {con && <Comparacion key={detalle.edicion} id={id} con={con} />}
            </section>
          )}
          {cambios.length > 0 && (
            <section className="historial" aria-label="Historial">
              <h3>Historial</h3>
              <ul>
                {cambios.map((c) => (
                  <li key={c.que}>
                    {NOMBRE_DE_CAMBIO_DE_RECORRIDO[c.que]} el {textoDeDia(c.fecha)}
                    <span className="result-meta">{c.usuario}</span>
                  </li>
                ))}
              </ul>
            </section>
          )}
        </>
      )}
    </section>
  )
}

interface PublicarProps {
  detalle: DetalleDeVersion
  anterior: VersionDeRecorrido | null
  alPublicar: (cuerpo: {
    edicion: number
    publicada?: string
    cargo: string
    fecha: string
    sinDatosDePersonas: boolean
  }) => Promise<void>
  alRecargar: () => void
  alCancelar: () => void
}

/** Se ve todo el contenido antes de publicar: después no cambia. */
function Publicar({ detalle, anterior, alPublicar, alRecargar, alCancelar }: PublicarProps) {
  const [cargo, setCargo] = useState('')
  const [fecha, setFecha] = useState('')
  const [revisado, setRevisado] = useState(false)
  const [conflicto, setConflicto] = useState(false)
  const titulo = useRef<HTMLHeadingElement>(null)
  const { publicada, edicion, version } = detalle

  useEffect(() => {
    titulo.current?.focus()
  }, [])

  const publicar = async () => {
    try {
      await alPublicar({ edicion, ...(publicada && { publicada }), cargo, fecha, sinDatosDePersonas: revisado })
    } catch (e) {
      // Lo que se revisó ya no es lo último.
      setConflicto(e instanceof ErrorDeApi && e.codigo !== 'dato-invalido' && e.codigo !== 'sin-conexion')
      throw e
    }
  }

  return (
    <>
      <h3 ref={titulo} tabIndex={-1}>
        Publicar la versión {version.situacion.version}
      </h3>
      <p>
        La va a ver cualquiera, sin cuenta, y su contenido no se podrá cambiar ni borrar.{' '}
        {publicada
          ? `Reemplaza a la ${anterior ? `versión ${String(anterior.situacion.version)}` : 'versión publicada'}, que queda retirada.`
          : 'Ahora no hay ninguna publicada.'}
      </p>
      <button type="button" className="save-effector" onClick={alCancelar}>
        Volver al borrador
      </button>
      <ContenidoDeRecorrido {...detalle} />
      {publicada && (
        <>
          <h3>Qué cambia respecto de la publicada</h3>
          <Comparacion id={version.id} con={publicada} />
        </>
      )}
      <h3>Quién lo validó</h3>
      <Formulario boton="Publicar" alEnviar={publicar}>
        <Campo
          etiqueta="Cargo de quien lo validó"
          ayuda="Por ejemplo, «Coordinación del Programa». Sin nombres."
          required
          maxLength={200}
          value={cargo}
          alEscribir={setCargo}
        />
        <Campo etiqueta="Qué día lo validó" type="date" required max={hoy()} value={fecha} alEscribir={setFecha} />
        <Casilla
          etiqueta="Revisé todo el contenido: no tiene nombres ni datos de personas"
          marcada={revisado}
          alMarcar={setRevisado}
        />
      </Formulario>
      {conflicto && (
        <button type="button" className="save-effector" onClick={alRecargar}>
          Cargar lo último
        </button>
      )}
    </>
  )
}
