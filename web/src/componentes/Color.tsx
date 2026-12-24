import { colorDe } from '../colores'

export function Color({ tipo }: { tipo: string }) {
  return <span className="type-swatch" style={{ background: colorDe(tipo) }} aria-hidden="true" />
}
