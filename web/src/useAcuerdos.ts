import { useCallback, useEffect, useState } from 'react'
import { type Acuerdo, type Acuerdos, fueCancelada, pedir } from './api/cliente'
import { mensajeDe, useSesion } from './sesion'

interface Respuesta {
  de: string
  acuerdos: Acuerdos | null
  error: string | null
}

/**
 * Los acuerdos de una institución, solo con cuenta. Los que se vieron con otra cuenta o de otra institución no se muestran
 * nunca, ni mientras carga.
 */
export function useAcuerdos(institucion: string | null) {
  const { usuario, conCuenta } = useSesion()
  const [respuesta, setRespuesta] = useState<Respuesta | null>(null)
  const [intento, setIntento] = useState(0)
  const de = institucion && usuario && !usuario.debeCambiarClave ? `${usuario.id} ${institucion}` : null

  useEffect(() => {
    if (!de || !institucion) {
      return
    }
    const control = new AbortController()
    conCuenta(() => pedir('/api/v1/instituciones/{id}/acuerdos', { ruta: { id: institucion }, senal: control.signal })).then(
      (acuerdos) => {
        if (!control.signal.aborted) {
          setRespuesta({ de, acuerdos, error: null })
        }
      },
      (error: unknown) => {
        if (!control.signal.aborted && !fueCancelada(error)) {
          setRespuesta({ de, acuerdos: null, error: mensajeDe(error) })
        }
      },
    )
    return () => {
      control.abort()
    }
    // Con `usuario`: si la sesión venció, al volver a ingresar se piden de nuevo.
  }, [de, institucion, intento, usuario, conCuenta])

  const recargar = useCallback(() => {
    setIntento((n) => n + 1)
  }, [])

  /** Muestra lo que devolvió un cambio, sin esperar a que se pidan de nuevo. */
  const actualizar = useCallback((acuerdo: Acuerdo) => {
    setRespuesta((anterior) => {
      if (!anterior?.acuerdos) {
        return anterior
      }
      const { acuerdos } = anterior.acuerdos
      const nuevos = acuerdos.some((a) => a.id === acuerdo.id)
        ? acuerdos.map((a) => (a.id === acuerdo.id ? acuerdo : a))
        : [acuerdo, ...acuerdos]
      return { ...anterior, acuerdos: { ...anterior.acuerdos, acuerdos: nuevos } }
    })
  }, [])

  const actual = de && respuesta?.de === de ? respuesta : null
  return { conAcceso: de !== null, acuerdos: actual?.acuerdos ?? null, error: actual?.error ?? null, recargar, actualizar }
}
