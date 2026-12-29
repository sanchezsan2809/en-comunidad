import { MenuDeCuenta } from './MenuDeCuenta'

interface Props {
  guardadas: number
  alAbrirMiRed: () => void
  alVerTodo: () => void
  alVerCuentas: () => void
}

export function Encabezado({ guardadas, alAbrirMiRed, alVerTodo, alVerCuentas }: Props) {
  return (
    <header>
      <a className="brand" href="/">
        <span className="brand-icon" aria-hidden="true">
          ↗
        </span>
        <span>
          Red territorial <strong>Pilar</strong>
        </span>
      </a>
      <button type="button" className="light-button" aria-haspopup="dialog" onClick={alAbrirMiRed}>
        Mi red <span className="count">{guardadas}</span>
      </button>
      <button type="button" className="light-button" onClick={alVerTodo}>
        Ver todo Pilar
      </button>
      <MenuDeCuenta alVerCuentas={alVerCuentas} />
    </header>
  )
}
