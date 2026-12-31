import { type ComponentProps, type ReactNode, useId, useState } from 'react'
import { mensajeDe } from '../sesion'

interface Props {
  boton: string
  children: ReactNode
  /** Si falla, el mensaje se muestra acá y lo escrito queda. */
  alEnviar: () => Promise<void>
}

export function Formulario({ boton, children, alEnviar }: Props) {
  const [enviando, setEnviando] = useState(false)
  const [error, setError] = useState('')

  const enviar = async () => {
    if (enviando) {
      return
    }
    setEnviando(true)
    setError('')
    try {
      await alEnviar()
    } catch (e) {
      setError(mensajeDe(e))
    } finally {
      setEnviando(false)
    }
  }

  return (
    <form
      className="formulario"
      onSubmit={(e) => {
        e.preventDefault()
        void enviar()
      }}
    >
      {children}
      {error && (
        <p className="aviso" role="alert">
          {error}
        </p>
      )}
      {/* Sin `disabled`: si no, el foco se pierde al enviar. */}
      <button type="submit" className="principal" aria-disabled={enviando}>
        {enviando ? 'Enviando…' : boton}
      </button>
    </form>
  )
}

interface CampoProps extends Omit<ComponentProps<'input'>, 'id' | 'onChange'> {
  etiqueta: string
  ayuda?: string
  alEscribir: (valor: string) => void
}

export function Campo({ etiqueta, ayuda, alEscribir, ...input }: CampoProps) {
  const id = useId()
  return (
    <div>
      <label htmlFor={id}>{etiqueta}</label>
      <input
        type="text"
        {...input}
        id={id}
        aria-describedby={ayuda && `${id}-ayuda`}
        onChange={(e) => {
          alEscribir(e.target.value)
        }}
      />
      {ayuda && (
        <p className="small" id={`${id}-ayuda`}>
          {ayuda}
        </p>
      )}
    </div>
  )
}

interface AreaProps extends Omit<ComponentProps<'textarea'>, 'id' | 'onChange'> {
  etiqueta: string
  ayuda?: string
  alEscribir: (valor: string) => void
}

export function AreaDeTexto({ etiqueta, ayuda, alEscribir, ...area }: AreaProps) {
  const id = useId()
  return (
    <div>
      <label htmlFor={id}>{etiqueta}</label>
      <textarea
        rows={2}
        {...area}
        id={id}
        aria-describedby={ayuda && `${id}-ayuda`}
        onChange={(e) => {
          alEscribir(e.target.value)
        }}
      />
      {ayuda && (
        <p className="small" id={`${id}-ayuda`}>
          {ayuda}
        </p>
      )}
    </div>
  )
}

interface OpcionesProps {
  etiqueta: string
  valor: string
  /** Pares de código y nombre. */
  opciones: string[][]
  /** Si está, se puede dejar sin elegir, y esto es lo que dice. */
  ninguna?: string
  alElegir: (valor: string) => void
}

/** Lista en la que hay que elegir: arranca vacía, para no decidir por quien completa el formulario. */
export function Opciones({ etiqueta, valor, opciones, ninguna, alElegir }: OpcionesProps) {
  return (
    <label>
      {etiqueta}
      <select
        required={ninguna === undefined}
        value={valor}
        onChange={(e) => {
          alElegir(e.target.value)
        }}
      >
        <option value="">{ninguna ?? 'Elegí una opción'}</option>
        {opciones.map(([codigo, nombre]) => (
          <option key={codigo} value={codigo}>
            {nombre}
          </option>
        ))}
      </select>
    </label>
  )
}

interface CasillaProps {
  etiqueta: string
  marcada: boolean
  alMarcar: (marcada: boolean) => void
}

/** Casilla que hay que marcar para poder enviar. */
export function Casilla({ etiqueta, marcada, alMarcar }: CasillaProps) {
  return (
    <label className="casilla">
      <input
        type="checkbox"
        required
        checked={marcada}
        onChange={(e) => {
          alMarcar(e.target.checked)
        }}
      />
      {etiqueta}
    </label>
  )
}
