import { useCallback, useEffect, useState } from 'react'
import { fueCancelada, pedir, type Relevamiento } from './api/cliente'
import { mensajeDe } from './sesion'

interface Respuesta {
  pedido: string
  relevamiento: Relevamiento | null
  error: string | null
}

/**
 * Se pide recién cuando hace falta.
 *
 * @param localidad vacía para todo el partido
 */
export function useRelevamiento(localidad: string, pedirlo: boolean) {
  const [respuesta, setRespuesta] = useState<Respuesta | null>(null)
  const [intento, setIntento] = useState(0)
  const pedido = `${String(intento)} ${localidad}`

  useEffect(() => {
    if (!pedirlo) {
      return
    }
    const control = new AbortController()
    pedir('/api/v1/relevamiento', { consulta: localidad ? { localidad } : {}, senal: control.signal }).then(
      (relevamiento) => {
        setRespuesta({ pedido, relevamiento, error: null })
      },
      (error: unknown) => {
        if (!fueCancelada(error)) {
          setRespuesta({ pedido, relevamiento: null, error: mensajeDe(error) })
        }
      },
    )
    return () => {
      control.abort()
    }
  }, [pedido, localidad, pedirlo])

  const reintentar = useCallback(() => {
    setIntento((n) => n + 1)
  }, [])

  // La respuesta de otra localidad no se muestra: los números no serían los de la elegida.
  const actual = respuesta?.pedido === pedido ? respuesta : null
  return { relevamiento: actual?.relevamiento ?? null, error: actual?.error ?? null, reintentar }
}
