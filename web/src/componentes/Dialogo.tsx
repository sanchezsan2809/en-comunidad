import { type ReactNode, useId, useLayoutEffect, useRef } from 'react'

interface Props {
  titulo: string
  children: ReactNode
  alCerrar: () => void
}

/** Diálogo para un formulario. Se monta al abrirlo; el navegador devuelve el foco al cerrarlo. */
export function Dialogo({ titulo, children, alCerrar }: Props) {
  const dialogo = useRef<HTMLDialogElement>(null)
  const id = useId()

  useLayoutEffect(() => {
    const abierto = dialogo.current
    if (!abierto?.open) {
      abierto?.showModal()
      // Si no, el foco va a «Cerrar», que está primero.
      abierto?.querySelector<HTMLElement>('input:not([type=hidden]), select, textarea')?.focus()
    }
    // Se cierra antes de sacarlo de la página: si no, el navegador no devuelve el foco.
    return () => {
      abierto?.close()
    }
  }, [])

  return (
    <dialog ref={dialogo} className="dialogo" aria-labelledby={id} onCancel={alCerrar}>
      <div className="dialog-heading">
        <h2 id={id}>{titulo}</h2>
        <button type="button" className="light-button" onClick={alCerrar}>
          Cerrar
        </button>
      </div>
      {children}
    </dialog>
  )
}
