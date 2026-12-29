import 'leaflet/dist/leaflet.css'
import * as L from 'leaflet'
import { useEffect, useEffectEvent, useRef } from 'react'
import type { Institucion, Perimetros } from '../../api/cliente'
import type { Resultado } from '../../useDirectorio'
import { iconoDe } from './icono'
import { estaUbicada, marcasDe } from './puntos'

export interface PropsDelMapa {
  resultado: Resultado | null
  perimetros: Perimetros | null
  /** Institución con la ficha abierta. */
  abierta: Institucion | null
  alAbrir: (institucion: Institucion) => void
  alElegirLocalidad: (localidad: string) => void
  alCambiarFondo: (disponible: boolean) => void
}

const CENTRO: L.LatLngTuple = [-34.448, -58.9]
const FALLAS_TOLERADAS = 5
const ZOOM_CON_NOMBRES = 11

/**
 * Mapa de Leaflet. React decide qué se muestra y cada efecto actualiza una capa.
 * Los marcadores no reciben foco: todo lo que muestran está en el listado, que sí se recorre con teclado.
 */
export default function Mapa(props: PropsDelMapa) {
  const { resultado, perimetros, abierta } = props
  const contenedor = useRef<HTMLDivElement>(null)
  const mapa = useRef<L.Map | null>(null)
  const marcadores = useRef(new Map<string, L.Marker>())

  const abrir = useEffectEvent(props.alAbrir)
  const elegirLocalidad = useEffectEvent(props.alElegirLocalidad)
  const cambiarFondo = useEffectEvent(props.alCambiarFondo)

  useEffect(() => {
    if (!contenedor.current) {
      return
    }
    const animar = !window.matchMedia('(prefers-reduced-motion: reduce)').matches
    const nuevo = L.map(contenedor.current, {
      zoomControl: false,
      zoomAnimation: animar,
      fadeAnimation: animar,
      markerZoomAnimation: animar,
      inertia: animar,
    }).setView(CENTRO, 12)
    L.control.zoom({ position: 'topright', zoomInTitle: 'Acercar', zoomOutTitle: 'Alejar' }).addTo(nuevo)

    let fallas = 0
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      // La política de OpenStreetMap pide identificar el sitio: el Referer no se puede ocultar.
      referrerPolicy: 'strict-origin-when-cross-origin',
      attribution:
        '© <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a>',
    })
      .on('tileerror', () => {
        fallas += 1
        if (fallas > FALLAS_TOLERADAS) {
          cambiarFondo(false)
        }
      })
      .on('tileload', () => {
        fallas = 0
        cambiarFondo(true)
      })
      .addTo(nuevo)

    const mostrarNombres = () => {
      contenedor.current?.classList.toggle('sin-nombres', nuevo.getZoom() < ZOOM_CON_NOMBRES)
    }
    nuevo.on('zoomend', mostrarNombres)
    mapa.current = nuevo
    return () => {
      mapa.current = null
      // Leaflet deja programado el final del acercamiento y remove() no lo cancela: sin el mapa, fallaría.
      Object.assign(nuevo, { _animatingZoom: false })
      nuevo.remove()
    }
  }, [])

  const localidad = resultado?.red?.origen?.localidad ?? resultado?.busqueda.localidad

  useEffect(() => {
    if (!mapa.current || !perimetros) {
      return
    }
    const capa = L.geoJSON(perimetros as GeoJSON.FeatureCollection, {
      style: (f) => estiloDelPerimetro(nombreDe(f) === localidad),
      onEachFeature: (f, contorno) => {
        const nombre = nombreDe(f)
        contorno
          .bindTooltip(texto(nombre), { permanent: true, direction: 'center', className: 'locality-label' })
          .on('click', () => {
            elegirLocalidad(nombre)
          })
      },
    }).addTo(mapa.current)
    return () => {
      capa.remove()
    }
  }, [perimetros, localidad])

  useEffect(() => {
    if (!mapa.current) {
      return
    }
    const capa = L.layerGroup().addTo(mapa.current)
    const porId = marcadores.current
    const centro = centroDelRadio(resultado)
    if (centro) {
      L.circle(centro.punto, {
        radius: centro.metros,
        color: '#256f8c',
        weight: 2,
        dashArray: '7 5',
        fillColor: '#4494b1',
        fillOpacity: 0.055,
        interactive: false,
      }).addTo(capa)
    }
    for (const marca of marcasDe(resultado)) {
      const { institucion, esOrigen, esReferente } = marca
      const marcador = L.marker(coordenadas(institucion.punto), {
        icon: iconoDe(marca),
        keyboard: false,
        zIndexOffset: esOrigen ? 1000 : 0,
      })
        .bindTooltip(texto(institucion.nombre + (esReferente ? ' · referente de articulación' : '')), {
          direction: 'top',
        })
        .on('click', () => {
          abrir(institucion)
        })
        .addTo(capa)
      porId.set(institucion.id, marcador)
    }
    return () => {
      porId.clear()
      capa.remove()
    }
  }, [resultado])

  // Encuadra al cambiar la búsqueda. Abrir una ficha no mueve el mapa.
  useEffect(() => {
    const limites = limitesDe(resultado, perimetros)
    if (mapa.current && limites.isValid()) {
      mapa.current.fitBounds(limites, { padding: [32, 32] })
    }
  }, [resultado, perimetros])

  useEffect(() => {
    const marcador = abierta && marcadores.current.get(abierta.id)
    if (!marcador) {
      return
    }
    const altura = marcador.options.zIndexOffset ?? 0
    marcador.openTooltip().setZIndexOffset(2000)
    return () => {
      marcador.setZIndexOffset(altura)
      marcador.closeTooltip()
    }
  }, [abierta])

  return <div ref={contenedor} className="map" />
}

const coordenadas = (p: { latitud: number; longitud: number }): L.LatLngTuple => [p.latitud, p.longitud]

const nombreDe = (f: GeoJSON.Feature | undefined) => (f?.properties as { nombre: string } | undefined)?.nombre ?? ''

/** Leaflet interpreta los textos como HTML. Los nombres vienen de los datos, así que se pasan como texto. */
function texto(contenido: string): HTMLElement {
  const elemento = document.createElement('span')
  elemento.textContent = contenido
  return elemento
}

const estiloDelPerimetro = (activo: boolean): L.PathOptions => ({
  color: activo ? '#24735b' : '#728b78',
  weight: activo ? 2.6 : 1.2,
  fillColor: activo ? '#4e9d71' : '#86aa8b',
  fillOpacity: activo ? 0.14 : 0.035,
})

function centroDelRadio(resultado: Resultado | null) {
  const { origen, alcance } = resultado?.red ?? {}
  return origen?.punto && alcance?.radioKm
    ? { punto: coordenadas(origen.punto), metros: alcance.radioKm * 1000 }
    : null
}

/** El radio, la localidad elegida o todo el partido; además, siempre, el punto de partida y sus referentes. */
function limitesDe(resultado: Resultado | null, perimetros: Perimetros | null): L.LatLngBounds {
  const limites = L.latLngBounds([])
  const centro = centroDelRadio(resultado)
  const localidad = resultado?.red?.origen?.localidad ?? resultado?.busqueda.localidad
  if (centro) {
    limites.extend(L.latLng(centro.punto).toBounds(centro.metros * 2))
  } else {
    const elegidos = perimetros?.features.filter((f) => f.geometry && (!localidad || f.properties.nombre === localidad))
    for (const [lon = 0, lat = 0] of elegidos?.flatMap((f) => f.geometry?.coordinates.flat(2) ?? []) ?? []) {
      limites.extend([lat, lon])
    }
  }
  const sinPerimetro = !limites.isValid()
  for (const { institucion, esOrigen, esReferente } of marcasDe(resultado)) {
    if (estaUbicada(institucion) && (sinPerimetro || esOrigen || esReferente)) {
      limites.extend(coordenadas(institucion.punto))
    }
  }
  return limites
}
