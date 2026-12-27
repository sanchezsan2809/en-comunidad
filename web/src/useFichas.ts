import { useCallback, useEffect, useEffectEvent, useState } from 'react'
import { type Ficha, type Institucion, pedir } from './api/cliente'
import { sonLaMisma } from './miRed'

/** Las fichas completas de varias instituciones, por `id`. Conserva las que ya llegaron. */
export function useFichas(instituciones: readonly Institucion[]) {
  const [fichas, setFichas] = useState<ReadonlyMap<string, Ficha>>(new Map())
  const [falloEn, setFalloEn] = useState<string | null>(null)
  const [intento, setIntento] = useState(0)
  const pedido = JSON.stringify([intento, ...instituciones.map((i) => i.id)])
  const faltantes = useEffectEvent(() => instituciones.filter((i) => !fichas.has(i.id)))

  useEffect(() => {
    const control = new AbortController()
    for (const institucion of faltantes()) {
      const { id } = institucion
      pedir('/api/v1/instituciones/{id}', { ruta: { id }, senal: control.signal })
        .then((ficha) => {
          // Si el directorio cambió con la página abierta, el `id` puede ser de otra.
          if (!sonLaMisma(ficha.institucion, institucion)) {
            throw new Error('La ficha es de otra institución')
          }
          if (!control.signal.aborted) {
            setFichas((previas) => new Map(previas).set(id, ficha))
          }
        })
        .catch(() => {
          if (!control.signal.aborted) {
            setFalloEn(pedido)
          }
        })
    }
    return () => {
      control.abort()
    }
  }, [pedido])

  const reintentar = useCallback(() => {
    setIntento((n) => n + 1)
  }, [])

  return { fichas, completas: instituciones.every((i) => fichas.has(i.id)), fallo: falloEn === pedido, reintentar }
}
