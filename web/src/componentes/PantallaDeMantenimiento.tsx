import { useCallback, useEffect, useRef, useState } from 'react'
import { type Catalogos, pedir, type VersionDeRecorrido } from '../api/cliente'
import { mensajeDe, useSesion } from '../sesion'
import { NOMBRE_DE_ESTADO_DE_RECORRIDO, textoDeFecha } from '../textos'
import { VersionAbierta } from './VersionAbierta'

interface Props {
  catalogos: Catalogos | null
  /** Cambió qué recorridos ve todo el mundo. */
  alPublicar: () => void
  alVolver: () => void
}

/**
 * Las versiones de cada recorrido, para administración (RF-38). Qué versión está abierta no va en la dirección: diría de qué
 * situación se trata.
 */
export function PantallaDeMantenimiento({ catalogos, alPublicar, alVolver }: Props) {
  const { usuario, conCuenta, pedirIngreso } = useSesion()
  const [versiones, setVersiones] = useState<VersionDeRecorrido[] | null>(null)
  const [error, setError] = useState('')
  const [aviso, setAviso] = useState('')
  const [abierta, setAbierta] = useState<string | null>(null)
  const titulo = useRef<HTMLHeadingElement>(null)
  const puede = usuario?.rol === 'ADMINISTRACION' && !usuario.debeCambiarClave

  useEffect(() => {
    titulo.current?.focus()
  }, [])

  const cargar = useCallback(async () => {
    try {
      setVersiones((await conCuenta(() => pedir('/api/v1/recorridos/versiones'))).versiones)
      setError('')
    } catch (e) {
      setError(mensajeDe(e))
    }
  }, [conCuenta])

  useEffect(() => {
    if (puede) {
      // eslint-disable-next-line react-hooks/set-state-in-effect -- El estado cambia al llegar la respuesta.
      void cargar()
    }
  }, [usuario, puede, cargar])

  const situaciones = [...new Map(versiones?.map((v) => [v.situacion.codigo, v.situacion.nombre]))]
  const deLaMisma = (id: string) => {
    const codigo = versiones?.find((v) => v.id === id)?.situacion.codigo
    return versiones?.filter((v) => v.situacion.codigo === codigo) ?? []
  }

  return (
    <main className="cuentas mantenimiento">
      <button type="button" className="light-button" onClick={alVolver}>
        Volver al directorio
      </button>
      <h1 ref={titulo} tabIndex={-1}>
        Mantener recorridos
      </h1>
      <p role="status">{aviso}</p>
      {usuario === null && (
        <>
          <p>Para mantener los recorridos hay que ingresar.</p>
          <button type="button" className="save-effector" onClick={pedirIngreso}>
            Ingresar con una cuenta
          </button>
        </>
      )}
      {usuario && !puede && (
        <p>{usuario.debeCambiarClave ? 'Antes, cambiá tu clave temporal.' : 'Esta pantalla es solo para administración.'}</p>
      )}
      {error && (
        <div className="aviso" role="alert">
          <p>{error}</p>
          <button type="button" className="save-effector" onClick={() => void cargar()}>
            Volver a intentar
          </button>
        </div>
      )}
      {puede && abierta && (
        <VersionAbierta
          key={abierta}
          id={abierta}
          hermanas={deLaMisma(abierta)}
          catalogos={catalogos}
          alCrear={(nueva) => {
            setAviso(`Creaste la versión ${String(nueva.version.situacion.version)}, en borrador.`)
            setAbierta(nueva.version.id)
            void cargar()
          }}
          alPublicar={(mensaje) => {
            setAviso(mensaje)
            void cargar()
            alPublicar()
          }}
          alCerrar={() => {
            setAviso('')
            setAbierta(null)
            void cargar()
            titulo.current?.focus()
          }}
        />
      )}
      {puede && !abierta && (
        <>
          <p>
            Cada recorrido tiene versiones. Una versión publicada la ve cualquiera, sin cuenta, y no cambia: para corregirla se
            crea otra, se valida y se publica.
          </p>
          {!versiones && !error && <p>Cargando las versiones…</p>}
          {situaciones.map(([codigo, nombre]) => (
            <section key={codigo} aria-label={nombre}>
              <h2>{nombre}</h2>
              <ul className="lista-de-cuentas">
                {versiones
                  ?.filter((v) => v.situacion.codigo === codigo)
                  .map(({ id, situacion, validadoPor, validado }) => (
                    <li key={id}>
                      <h3>Versión {situacion.version}</h3>
                      <span className="pending-badge">{NOMBRE_DE_ESTADO_DE_RECORRIDO[situacion.estado]}</span>
                      {validadoPor && validado && (
                        <span className="result-meta">
                          La validó: {validadoPor}, el {textoDeFecha(validado)}
                        </span>
                      )}
                      <div className="popup-actions">
                        <button
                          type="button"
                          className="save-effector"
                          aria-label={`${situacion.estado === 'BORRADOR' ? 'Editar' : 'Ver'} la versión ${String(situacion.version)} de ${nombre}`}
                          onClick={() => {
                            setAviso('')
                            setAbierta(id)
                          }}
                        >
                          {situacion.estado === 'BORRADOR' ? 'Editar' : 'Ver'}
                        </button>
                      </div>
                    </li>
                  ))}
              </ul>
            </section>
          ))}
        </>
      )}
    </main>
  )
}
