import { useCallback, useEffect, useState } from 'react'
import { type ConsultaDeRecorrido, enviar, fueCancelada, type Recorrido } from './api/cliente'
import { mensajeDe } from './sesion'

interface Respuesta {
  pedido: string
  /** Escuela y situación. Con otras, los pasos anteriores no sirven ni mientras carga. */
  tema: string
  recorrido: Recorrido | null
  error: string | null
}

/**
 * Los pasos para lo elegido, o nada si falta elegir. Mientras cambia una respuesta se siguen viendo los anteriores; si la
 * consulta falla, no: podrían ser los que no corresponden.
 */
export function useRecorrido(consulta: ConsultaDeRecorrido | null) {
  const [respuesta, setRespuesta] = useState<Respuesta | null>(null)
  const [intento, setIntento] = useState(0)
  const cuerpo = consulta && JSON.stringify(consulta)
  const tema = consulta && [consulta.escuela, consulta.situacion, consulta.version].join(' ')
  const pedido = cuerpo && `${String(intento)}${cuerpo}`

  useEffect(() => {
    if (!cuerpo || !tema || !pedido) {
      return
    }
    const control = new AbortController()
    enviar('post', '/api/v1/recorridos/consulta', JSON.parse(cuerpo) as ConsultaDeRecorrido, undefined, control.signal).then(
      (recorrido) => {
        // Una respuesta vieja no puede pisar a la actual.
        if (!control.signal.aborted) {
          setRespuesta({ pedido, tema, recorrido, error: null })
        }
      },
      (error: unknown) => {
        if (!control.signal.aborted && !fueCancelada(error)) {
          setRespuesta({ pedido, tema, recorrido: null, error: mensajeDe(error) })
        }
      },
    )
    return () => {
      control.abort()
    }
  }, [cuerpo, tema, pedido])

  const reintentar = useCallback(() => {
    setIntento((n) => n + 1)
  }, [])

  const actual = respuesta && respuesta.tema === tema ? respuesta : null
  const cargando = pedido !== null && actual?.pedido !== pedido
  return { recorrido: actual?.recorrido ?? null, error: cargando ? null : (actual?.error ?? null), cargando, reintentar }
}
