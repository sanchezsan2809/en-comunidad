export function Encabezado({ alVerTodo }: { alVerTodo: () => void }) {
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
      <button type="button" className="light-button" onClick={alVerTodo}>
        Ver todo Pilar
      </button>
    </header>
  )
}
