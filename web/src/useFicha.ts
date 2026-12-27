import { useCallback, useEffect, useState } from 'react'
import { type Ficha, pedir } from './api/cliente'

interface Respuesta {
  pedido: string
  /** `null` si la consulta falló. */
  ficha: Ficha | null
}

/** Los datos completos de una institución. Los de otra nunca se muestran, ni siquiera mientras carga. */
export function useFicha(id: string) {
  const [respuesta, setRespuesta] = useState<Respuesta | null>(null)
  const [intento, setIntento] = useState(0)
  const pedido = `${String(intento)}-${id}`

  useEffect(() => {
    const control = new AbortController()
    pedir('/api/v1/instituciones/{id}', { ruta: { id }, senal: control.signal }).then(
      (ficha) => {
        // Una respuesta que llega después de cambiar de ficha no puede pisar a la actual.
        if (!control.signal.aborted) {
          setRespuesta({ pedido, ficha })
        }
      },
      () => {
        if (!control.signal.aborted) {
          setRespuesta({ pedido, ficha: null })
        }
      },
    )
    return () => {
      control.abort()
    }
  }, [pedido, id])

  const reintentar = useCallback(() => {
    setIntento((n) => n + 1)
  }, [])

  const actual = respuesta?.pedido === pedido ? respuesta : null
  return { ficha: actual?.ficha ?? null, cargando: actual === null, reintentar }
}
