import { useCallback, useEffect, useMemo, useSyncExternalStore } from 'react'

const CAMPOS = ['origen', 'alcance', 'localidad', 'tipo', 'necesidad', 'recursero', 'conPunto', 'vista'] as const

/** Un recorrido no lleva nada más: junto a esa vista, la institución diría qué escuela consultó (ADR 12). */
const camposDe = (vista: string | null | undefined) => (vista === 'recorrido' ? (['vista'] as const) : CAMPOS)

/** Lo que la persona eligió, tal como está en la URL. `vista` es la pantalla, si no es la del directorio. Los valores se validan al consultar, no al leerlos. */
export type Busqueda = Partial<Record<(typeof CAMPOS)[number], string>>

export function leerBusqueda(search: string): Busqueda {
  const parametros = new URLSearchParams(search)
  const busqueda: Busqueda = {}
  for (const campo of camposDe(parametros.get('vista'))) {
    const valor = parametros.get(campo)
    if (valor) {
      busqueda[campo] = valor
    }
  }
  return busqueda
}

export function escribirBusqueda(busqueda: Busqueda): string {
  const parametros = new URLSearchParams()
  for (const campo of camposDe(busqueda.vista)) {
    const valor = busqueda[campo]
    if (valor) {
      parametros.set(campo, valor)
    }
  }
  return parametros.size > 0 ? `?${parametros.toString()}` : ''
}

const oyentes = new Set<() => void>()
const avisar = () => {
  oyentes.forEach((oyente) => {
    oyente()
  })
}

/** Lo pone una pantalla con algo sin guardar. Dice si se puede salir. */
let permiso: (() => boolean) | null = null
let direccion = ''

/** Pregunta antes de cambiar de pantalla, también con el botón de volver del navegador. Devuelve cómo dejar de preguntar. */
export function preguntarAntesDeSalir(seSale: () => boolean) {
  permiso = seSale
  direccion = window.location.pathname + window.location.search
  return () => {
    permiso = null
  }
}

/** Para salir de algo sin guardar sin cambiar de pantalla. */
export const sePuedeSalir = () => !permiso || permiso()

function alVolver() {
  if (!sePuedeSalir()) {
    // El navegador ya cambió la dirección: se la repone antes de que alguien la lea.
    window.history.pushState(null, '', direccion)
    return
  }
  avisar()
}

function suscribir(oyente: () => void) {
  if (oyentes.size === 0) {
    window.addEventListener('popstate', alVolver)
  }
  oyentes.add(oyente)
  return () => {
    oyentes.delete(oyente)
    if (oyentes.size === 0) {
      window.removeEventListener('popstate', alVolver)
    }
  }
}

function navegar(busqueda: Busqueda) {
  const destino = escribirBusqueda(busqueda)
  if (destino !== window.location.search && sePuedeSalir()) {
    window.history.pushState(null, '', window.location.pathname + destino)
    avisar()
  }
}

/** La URL es la única fuente del estado de búsqueda: por eso se puede compartir, recargar y volver atrás. */
export function useBusqueda() {
  const search = useSyncExternalStore(suscribir, () => window.location.search)
  const busqueda = useMemo(() => leerBusqueda(search), [search])
  useEffect(() => {
    // Una dirección escrita a mano puede traer algo más.
    if (busqueda.vista === 'recorrido' && search !== escribirBusqueda(busqueda)) {
      window.history.replaceState(null, '', window.location.pathname + escribirBusqueda(busqueda))
    }
  }, [busqueda, search])
  const cambiar = useCallback((cambios: Busqueda) => {
    navegar({ ...leerBusqueda(window.location.search), ...cambios })
  }, [])
  const limpiar = useCallback(() => {
    navegar({})
  }, [])
  return { busqueda, cambiar, limpiar }
}
