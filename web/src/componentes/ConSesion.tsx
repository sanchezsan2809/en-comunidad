import { type ReactNode, useCallback, useEffect, useMemo, useState } from 'react'
import { enviar, ErrorDeApi, pedir, type Usuario } from '../api/cliente'
import { ContextoDeSesion, type Sesion } from '../sesion'
import { CambioDeClave } from './CambioDeClave'
import { Ingreso } from './Ingreso'

/** Sabe quién ingresó y muestra los diálogos de la cuenta por encima de cualquier pantalla. */
export function ConSesion({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<Usuario | null | undefined>(undefined)
  const [dialogo, setDialogo] = useState<'ingreso' | 'vencida' | 'clave' | null>(null)
  const [aviso, setAviso] = useState('')

  useEffect(() => {
    const control = new AbortController()
    pedir('/api/v1/sesion', { senal: control.signal }).then(
      (sesion) => {
        // Si mientras tanto alguien ingresó, esta respuesta ya es vieja.
        setUsuario((actual) => (actual === undefined ? sesion.usuario : actual))
        if (sesion.usuario?.debeCambiarClave) {
          setDialogo('clave')
        }
      },
      () => {
        // Sin respuesta no hay cuenta, pero la consulta sigue. Si se intenta ingresar, el error se muestra ahí.
        if (!control.signal.aborted) {
          setUsuario((actual) => actual ?? null)
        }
      },
    )
    return () => {
      control.abort()
    }
  }, [])

  const conCuenta = useCallback(async <T,>(pedido: () => Promise<T>): Promise<T> => {
    try {
      return await pedido()
    } catch (error) {
      if (error instanceof ErrorDeApi && error.codigo === 'sin-sesion') {
        setDialogo('vencida')
      } else if (error instanceof ErrorDeApi && error.codigo === 'clave-temporal') {
        setDialogo('clave')
      }
      throw error
    }
  }, [])

  const sesion = useMemo<Sesion>(
    () => ({
      usuario,
      conCuenta,
      ingresar: async (correo, clave) => {
        const { usuario: nuevo } = await enviar('post', '/api/v1/sesion', { correo, clave })
        setUsuario(nuevo)
        setDialogo(nuevo?.debeCambiarClave ? 'clave' : null)
        setAviso('Ingresaste con tu cuenta.')
      },
      cambiarClave: async (actual, nueva) => {
        const { usuario: nuevo } = await conCuenta(() => enviar('put', '/api/v1/sesion/clave', { actual, nueva }))
        setUsuario(nuevo)
        setDialogo(null)
        setAviso('Cambiaste tu clave.')
      },
      salir: async () => {
        await enviar('delete', '/api/v1/sesion', undefined)
        setUsuario(null)
        setDialogo(null)
        setAviso('Cerraste la sesión.')
      },
      pedirIngreso: () => {
        setDialogo('ingreso')
      },
      pedirCambioDeClave: () => {
        setDialogo('clave')
      },
    }),
    [usuario, conCuenta],
  )

  const cerrar = () => {
    setDialogo(null)
  }

  return (
    <ContextoDeSesion value={sesion}>
      {children}
      <p className="solo-lectores" role="status">
        {aviso}
      </p>
      {(dialogo === 'ingreso' || dialogo === 'vencida') && <Ingreso vencida={dialogo === 'vencida'} alCerrar={cerrar} />}
      {dialogo === 'clave' && usuario && <CambioDeClave usuario={usuario} alCerrar={cerrar} />}
    </ContextoDeSesion>
  )
}
