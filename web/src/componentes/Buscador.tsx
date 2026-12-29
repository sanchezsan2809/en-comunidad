import { type KeyboardEvent, useEffect, useId, useState } from 'react'
import { crearConsulta, fueCancelada, type Institucion } from '../api/cliente'

const LARGO_MINIMO = 2
const MAXIMO = 10
const ESPERA_MS = 250

interface Props {
  etiqueta?: string
  inicial: string
  alElegir: (institucion: Institucion) => void
}

type Sugerencias = { tipo: 'cerradas' } | { tipo: 'error' } | { tipo: 'abiertas'; opciones: Institucion[] }

/** Buscador con sugerencias. Sigue el patrón combobox de WAI-ARIA: el foco no sale del campo de texto. */
export function Buscador({ etiqueta = 'Institución de partida', inicial, alElegir }: Props) {
  const [texto, setTexto] = useState(inicial)
  const [sugerencias, setSugerencias] = useState<Sugerencias>({ tipo: 'cerradas' })
  const [activa, setActiva] = useState(-1)
  const [consultar] = useState(crearConsulta)
  const [buscado, setBuscado] = useState('')
  const id = useId()
  const opciones = sugerencias.tipo === 'abiertas' ? sugerencias.opciones : []
  const abierto = opciones.length > 0

  useEffect(() => {
    if (buscado.length < LARGO_MINIMO) {
      return
    }
    let vigente = true
    const espera = setTimeout(() => {
      consultar('/api/v1/instituciones', { consulta: { q: buscado } }).then(
        ({ instituciones }) => {
          if (vigente) {
            setSugerencias({ tipo: 'abiertas', opciones: instituciones.slice(0, MAXIMO) })
            setActiva(-1)
          }
        },
        (error: unknown) => {
          if (vigente && !fueCancelada(error)) {
            setSugerencias({ tipo: 'error' })
          }
        },
      )
    }, ESPERA_MS)
    return () => {
      vigente = false
      clearTimeout(espera)
    }
  }, [buscado, consultar])

  const cerrar = () => {
    setSugerencias({ tipo: 'cerradas' })
    setActiva(-1)
    setBuscado('')
  }

  const escribir = (nuevo: string) => {
    setTexto(nuevo)
    setBuscado(nuevo.trim())
    if (nuevo.trim().length < LARGO_MINIMO) {
      cerrar()
    }
  }

  const elegir = (institucion: Institucion) => {
    setTexto(institucion.nombre)
    cerrar()
    alElegir(institucion)
  }

  const alPresionar = (evento: KeyboardEvent) => {
    if (evento.key === 'Escape' && sugerencias.tipo !== 'cerradas') {
      evento.preventDefault()
      cerrar()
    } else if (evento.key === 'ArrowDown' && !abierto) {
      evento.preventDefault()
      setBuscado(texto.trim())
    } else if (abierto && (evento.key === 'ArrowDown' || evento.key === 'ArrowUp')) {
      evento.preventDefault()
      const paso = evento.key === 'ArrowDown' ? 1 : -1
      const siguiente = activa === -1 && paso === -1 ? opciones.length - 1 : activa + paso
      setActiva((siguiente + opciones.length) % opciones.length)
    } else if (evento.key === 'Enter') {
      // Como en el MVP, Enter sin haber marcado una opción elige la primera.
      const elegida = opciones[activa === -1 ? 0 : activa]
      if (elegida) {
        evento.preventDefault()
        elegir(elegida)
      }
    }
  }

  return (
    <>
      <label htmlFor={`${id}-texto`}>{etiqueta}</label>
      <div className="search-wrap">
        <span aria-hidden="true">⌕</span>
        <input
          id={`${id}-texto`}
          type="search"
          role="combobox"
          autoComplete="off"
          placeholder="Nombre, dirección o institución…"
          aria-autocomplete="list"
          aria-expanded={abierto}
          aria-controls={`${id}-lista`}
          aria-activedescendant={activa === -1 ? undefined : `${id}-${String(activa)}`}
          value={texto}
          onChange={(e) => {
            escribir(e.target.value)
          }}
          onKeyDown={alPresionar}
          onBlur={cerrar}
        />
      </div>
      <ul
        id={`${id}-lista`}
        className="suggestions"
        role="listbox"
        aria-label="Coincidencias de búsqueda"
        hidden={!abierto}
      >
        {opciones.map((i, n) => (
          <li
            key={i.id}
            id={`${id}-${String(n)}`}
            ref={n === activa ? (e) => { e?.scrollIntoView({ block: 'nearest' }) } : undefined}
            role="option"
            aria-selected={n === activa}
            // Evita que el campo pierda el foco, y se cierre la lista, antes de elegir.
            onMouseDown={(e) => {
              e.preventDefault()
            }}
            onClick={() => {
              elegir(i)
            }}
          >
            {i.nombre}
            <small>
              {i.localidad} · {i.tipo}
              {i.punto === null && ' · sede por confirmar'}
            </small>
          </li>
        ))}
      </ul>
      <div role="status">
        {sugerencias.tipo === 'abiertas' && !abierto && (
          <div className="suggestions empty">Sin coincidencias. Probá otra parte del nombre.</div>
        )}
        {sugerencias.tipo === 'error' && (
          <div className="suggestions empty">No pudimos buscar. Revisá la conexión y probá de nuevo.</div>
        )}
        {abierto && <span className="solo-lectores">{opciones.length} coincidencias. Usá las flechas para recorrerlas.</span>}
      </div>
    </>
  )
}
