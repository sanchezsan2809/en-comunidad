import { useCallback, useMemo, useSyncExternalStore } from 'react'

const CAMPOS = ['origen', 'alcance', 'localidad', 'tipo', 'necesidad', 'recursero', 'conPunto', 'vista'] as const

/** Lo que la persona eligió, tal como está en la URL. `vista` es la pantalla, si no es la del directorio. Los valores se validan al consultar, no al leerlos. */
export type Busqueda = Partial<Record<(typeof CAMPOS)[number], string>>

export function leerBusqueda(search: string): Busqueda {
  const parametros = new URLSearchParams(search)
  const busqueda: Busqueda = {}
  for (const campo of CAMPOS) {
    const valor = parametros.get(campo)
    if (valor) {
      busqueda[campo] = valor
    }
  }
  return busqueda
}

export function escribirBusqueda(busqueda: Busqueda): string {
  const parametros = new URLSearchParams()
  for (const campo of CAMPOS) {
    const valor = busqueda[campo]
    if (valor) {
      parametros.set(campo, valor)
    }
  }
  return parametros.size > 0 ? `?${parametros.toString()}` : ''
}

const oyentes = new Set<() => void>()

function suscribir(oyente: () => void) {
  oyentes.add(oyente)
  window.addEventListener('popstate', oyente)
  return () => {
    oyentes.delete(oyente)
    window.removeEventListener('popstate', oyente)
  }
}

function navegar(busqueda: Busqueda) {
  const destino = escribirBusqueda(busqueda)
  if (destino !== window.location.search) {
    window.history.pushState(null, '', window.location.pathname + destino)
    oyentes.forEach((avisar) => {
      avisar()
    })
  }
}

/** La URL es la única fuente del estado de búsqueda: por eso se puede compartir, recargar y volver atrás. */
export function useBusqueda() {
  const search = useSyncExternalStore(suscribir, () => window.location.search)
  const busqueda = useMemo(() => leerBusqueda(search), [search])
  const cambiar = useCallback((cambios: Busqueda) => {
    navegar({ ...leerBusqueda(window.location.search), ...cambios })
  }, [])
  const limpiar = useCallback(() => {
    navegar({})
  }, [])
  return { busqueda, cambiar, limpiar }
}
