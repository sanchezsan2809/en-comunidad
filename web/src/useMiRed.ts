import { useCallback, useEffect, useMemo, useState, useSyncExternalStore } from 'react'
import { type Institucion, pedir } from './api/cliente'
import { actualizarIds, buscarEn, type Guardada, leerSeleccion, sonLaMisma, suscribir } from './miRed'

export interface Entrada {
  guardada: Guardada
  /** `null` si no se la reconoce en el directorio o si todavía no se comparó. */
  institucion: Institucion | null
}

/** La selección guardada, comparada con el directorio completo. Sin nada guardado no consulta la API. */
export function useMiRed() {
  const { guardadas, persiste } = useSyncExternalStore(suscribir, leerSeleccion)
  const [directorio, setDirectorio] = useState<Institucion[] | null>(null)
  const [fallo, setFallo] = useState(false)
  const [intento, setIntento] = useState(0)
  const falta = guardadas.length > 0 && directorio === null

  useEffect(() => {
    if (!falta) {
      return
    }
    const control = new AbortController()
    pedir('/api/v1/instituciones', { senal: control.signal }).then(
      ({ instituciones }) => {
        if (!control.signal.aborted) {
          setFallo(false)
          setDirectorio(instituciones)
        }
      },
      () => {
        if (!control.signal.aborted) {
          setFallo(true)
        }
      },
    )
    return () => {
      control.abort()
    }
  }, [falta, intento])

  useEffect(() => {
    if (directorio) {
      actualizarIds(directorio)
    }
  }, [directorio, guardadas])

  const entradas = useMemo<Entrada[]>(
    () => guardadas.map((guardada) => ({ guardada, institucion: directorio && buscarEn(directorio, guardada) })),
    [guardadas, directorio],
  )
  const incluye = useCallback((i: Institucion) => guardadas.some((g) => sonLaMisma(g, i)), [guardadas])
  const reintentar = useCallback(() => {
    setIntento((n) => n + 1)
  }, [])

  return { entradas, persiste, comparada: directorio !== null, fallo: fallo && falta, incluye, reintentar }
}
