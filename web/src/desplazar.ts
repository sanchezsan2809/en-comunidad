/** Lleva la vista hasta un elemento y le da el foco, para que también lo encuentre un lector de pantalla. */
export function llevarA(elemento: HTMLElement | null, desplazar = true) {
  if (!elemento) {
    return
  }
  elemento.focus({ preventScroll: true })
  if (desplazar) {
    const sinMovimiento = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    elemento.scrollIntoView({ block: 'start', behavior: sinMovimiento ? 'auto' : 'smooth' })
  }
}

export const esCelular = () => window.matchMedia('(max-width: 800px)').matches
