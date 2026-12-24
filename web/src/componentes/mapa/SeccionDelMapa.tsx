import { lazy, Suspense, useState } from 'react'
import type { Resultado } from '../../useDirectorio'
import { Leyenda } from './Leyenda'
import type { PropsDelMapa } from './Mapa'
import { marcasDe } from './puntos'

// Leaflet se descarga aparte para no demorar el buscador. Si no llega, el resto de la página funciona igual.
const Mapa = lazy(() => import('./Mapa').catch(() => ({ default: SinMapa })))

export function SeccionDelMapa(props: Omit<PropsDelMapa, 'alCambiarFondo'>) {
  const [hayFondo, setHayFondo] = useState(true)
  const tipos = [...new Set(marcasDe(props.resultado).map((m) => m.institucion.tipo))].sort((a, b) =>
    a.localeCompare(b, 'es'),
  )
  return (
    <section className="map-section" aria-label="Mapa de localidades y efectores">
      <Suspense>
        <Mapa {...props} alCambiarFondo={setHayFondo} />
      </Suspense>
      <Leyenda tipos={tipos} />
      <div className="map-caption">
        <span className="boundary-key" />
        Perímetros de localidades <span className="caption-separator">·</span>
        <span>{pie(props.resultado)}</span>
      </div>
      {!hayFondo && <SinMapa />}
    </section>
  )
}

function SinMapa() {
  return (
    <div className="map-error" role="alert">
      No se pudo cargar el fondo cartográfico. El buscador y las fichas siguen disponibles.
    </div>
  )
}

function pie(resultado: Resultado | null): string {
  if (!resultado?.red) {
    return 'Seleccioná una institución para explorar su red'
  }
  const { alcance } = resultado.red
  return alcance.tipo === 'radio'
    ? `Radio de ${String(alcance.radioKm)} km + referentes de articulación`
    : `${alcance.localidad ?? 'Todas las localidades'} + referentes de articulación`
}
