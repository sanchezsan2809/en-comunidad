import { createContext, useContext } from 'react'
import { ErrorDeApi, type Usuario } from './api/cliente'

export interface Sesion {
  /** `null` si nadie ingresó. `undefined` mientras no se sabe. */
  usuario: Usuario | null | undefined
  ingresar: (correo: string, clave: string) => Promise<void>
  cambiarClave: (actual: string, nueva: string) => Promise<void>
  salir: () => Promise<void>
  /** Muestra el diálogo que corresponda: ingresar, o cambiar la clave si todavía es la temporal. */
  pedirIngreso: () => void
  pedirCambioDeClave: () => void
  /**
   * Hace un pedido que necesita cuenta. Si la sesión venció, abre el ingreso por encima y no toca la pantalla: lo escrito
   * queda, y al volver a ingresar se puede mandar de nuevo.
   */
  conCuenta: <T>(pedido: () => Promise<T>) => Promise<T>
}

export const ContextoDeSesion = createContext<Sesion | null>(null)

export function useSesion(): Sesion {
  const sesion = useContext(ContextoDeSesion)
  if (!sesion) {
    throw new Error('Falta <ConSesion>')
  }
  return sesion
}

export function mensajeDe(error: unknown): string {
  return error instanceof ErrorDeApi && error.codigo !== 'sin-conexion'
    ? error.message
    : 'No pudimos conectarnos. Revisá la conexión y probá de nuevo.'
}
