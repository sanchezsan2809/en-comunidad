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
