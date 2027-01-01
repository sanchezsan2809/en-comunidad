import { useState } from 'react'
import { mensajeDe, useSesion } from '../sesion'
import { NOMBRE_DE_ROL } from '../textos'
import { Dialogo } from './Dialogo'

interface Props {
  alVerCuentas: () => void
  alVerPropuestas: () => void
  alRevisar: () => void
  alMantener: () => void
}

/** «Ingresar» o, con la sesión abierta, lo que se puede hacer con la cuenta. */
export function MenuDeCuenta({ alVerCuentas, alVerPropuestas, alRevisar, alMantener }: Props) {
  const { usuario, pedirIngreso, pedirCambioDeClave, salir } = useSesion()
  const [abierto, setAbierto] = useState(false)
  const [error, setError] = useState('')

  const cerrar = () => {
    setAbierto(false)
    setError('')
  }

  const cerrarSesion = async () => {
    try {
      await salir()
      cerrar()
    } catch (e) {
      setError(mensajeDe(e))
    }
  }

  return (
    <>
      {/* Es siempre el mismo botón: al ingresar o salir, conserva el foco. */}
      <button
        type="button"
        className="light-button"
        aria-haspopup="dialog"
        onClick={() => {
          if (usuario) {
            setAbierto(true)
          } else {
            pedirIngreso()
          }
        }}
      >
        {usuario ? 'Mi cuenta' : 'Ingresar'}
      </button>
      {abierto && usuario && (
        <Dialogo titulo="Mi cuenta" alCerrar={cerrar}>
          <p>
            Ingresaste como <strong className="correo">{usuario.correo}</strong>, con el rol de{' '}
            {NOMBRE_DE_ROL[usuario.rol].toLowerCase()}.
            {usuario.institucion && ` Representás a ${usuario.institucion.nombre}.`}
          </p>
          {error && (
            <p className="aviso" role="alert">
              {error}
            </p>
          )}
          <div className="popup-actions">
            {!usuario.debeCambiarClave && (
              <button
                type="button"
                className="save-effector"
                onClick={() => {
                  cerrar()
                  alVerPropuestas()
                }}
              >
                Mis propuestas
              </button>
            )}
            {usuario.rol !== 'CONSULTA' && !usuario.debeCambiarClave && (
              <button
                type="button"
                className="save-effector"
                onClick={() => {
                  cerrar()
                  alRevisar()
                }}
              >
                Revisar propuestas
              </button>
            )}
            {usuario.rol === 'ADMINISTRACION' && !usuario.debeCambiarClave && (
              <button
                type="button"
                className="save-effector"
                onClick={() => {
                  cerrar()
                  alVerCuentas()
                }}
              >
                Gestionar cuentas
              </button>
            )}
            {usuario.rol === 'ADMINISTRACION' && !usuario.debeCambiarClave && (
              <button
                type="button"
                className="save-effector"
                onClick={() => {
                  cerrar()
                  alMantener()
                }}
              >
                Mantener recorridos
              </button>
            )}
            <button
              type="button"
              className="save-effector"
              onClick={() => {
                cerrar()
                pedirCambioDeClave()
              }}
            >
              Cambiar la clave
            </button>
            <button type="button" className="save-effector" onClick={() => void cerrarSesion()}>
              Cerrar sesión
            </button>
          </div>
        </Dialogo>
      )}
    </>
  )
}
