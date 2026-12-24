import { useEffect, useState } from 'react'
import { pedir, type Perimetros } from './api/cliente'

/** Contornos de las localidades. Son un complemento: si fallan, el mapa se muestra sin ellos. */
export function usePerimetros(hayDirectorio: boolean): Perimetros | null {
  const [perimetros, setPerimetros] = useState<Perimetros | null>(null)
  const faltan = hayDirectorio && perimetros === null

  useEffect(() => {
    if (!faltan) {
      return
    }
    const control = new AbortController()
    pedir('/api/v1/localidades', { senal: control.signal }).then(setPerimetros, () => undefined)
    return () => {
      control.abort()
    }
  }, [faltan])

  return perimetros
}
