import { useCallback, useEffect, useState } from 'react'
import { type Catalogos, ErrorDeApi, fueCancelada, pedir } from './api/cliente'

type Estado =
  | { tipo: 'cargando' }
  | { tipo: 'listo'; catalogos: Catalogos }
  | { tipo: 'error'; mensaje: string }

/** Los valores posibles de los filtros. Es la primera consulta: si falla, el directorio no está disponible. */
export function useCatalogos() {
  const [estado, setEstado] = useState<Estado>({ tipo: 'cargando' })
  const [intento, setIntento] = useState(0)

  useEffect(() => {
    const control = new AbortController()
    pedir('/api/v1/catalogos', { senal: control.signal }).then(
      (catalogos) => {
        setEstado({ tipo: 'listo', catalogos })
      },
      (error: unknown) => {
        if (!fueCancelada(error)) {
          setEstado({
            tipo: 'error',
            mensaje: error instanceof ErrorDeApi ? error.message : 'Algo falló al cargar el directorio.',
          })
        }
      },
    )
    return () => {
      control.abort()
    }
  }, [intento])

  const reintentar = useCallback(() => {
    setEstado({ tipo: 'cargando' })
    setIntento((n) => n + 1)
  }, [])

  return { estado, reintentar }
}
