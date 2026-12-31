import { useCallback, useEffect, useState } from 'react'
import { fueCancelada, pedir, type Situacion } from './api/cliente'
import { mensajeDe, useSesion } from './sesion'

interface Respuesta {
  pedido: string
  situaciones: Situacion[]
  error: string | null
}

/** Las que puede ver quien consulta. Un borrador deja de verse apenas se cierra la sesión que lo permitía. */
export function useSituaciones() {
  const { usuario } = useSesion()
  const [respuesta, setRespuesta] = useState<Respuesta | null>(null)
  const [intento, setIntento] = useState(0)
  // Hasta saber quién es no se pregunta: la respuesta depende de la cuenta.
  const pedido = usuario === undefined ? null : [intento, usuario?.id, usuario?.rol, usuario?.debeCambiarClave].join(' ')

  useEffect(() => {
    if (pedido === null) {
      return
    }
    const control = new AbortController()
    pedir('/api/v1/recorridos/situaciones', { senal: control.signal }).then(
      ({ situaciones }) => {
        setRespuesta({ pedido, situaciones, error: null })
      },
      (error: unknown) => {
        if (!fueCancelada(error)) {
          setRespuesta({ pedido, situaciones: [], error: mensajeDe(error) })
        }
      },
    )
    return () => {
      control.abort()
    }
  }, [pedido])

  const reintentar = useCallback(() => {
    setIntento((n) => n + 1)
  }, [])

  const actual = respuesta?.pedido === pedido ? respuesta : null
  return { situaciones: actual?.situaciones ?? [], error: actual?.error ?? null, cargando: actual === null, reintentar }
}
