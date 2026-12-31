import { textoDeTerritorio } from '../textos'

interface Props {
  /** Todas las del catálogo. */
  todas: string[]
  marcadas: string[]
  alMarcar: (marcadas: string[]) => void
}

/** El atajo marca cada localidad: «todo Pilar» no existe como valor, y así se ve qué se está afirmando. */
export function Localidades({ todas, marcadas, alMarcar }: Props) {
  const completas = todas.length > 0 && todas.every((l) => marcadas.includes(l))
  return (
    <fieldset>
      <legend>Para qué localidades</legend>
      <div className="localidades">
        <button
          type="button"
          className="save-effector"
          onClick={() => {
            alMarcar(completas ? [] : todas)
          }}
        >
          {completas ? 'Desmarcar todas' : `Marcar las ${String(todas.length)}`}
        </button>
        {todas.map((l) => (
          <label key={l} className="casilla">
            <input
              type="checkbox"
              checked={marcadas.includes(l)}
              onChange={(e) => {
                alMarcar(e.target.checked ? [...marcadas, l] : marcadas.filter((m) => m !== l))
              }}
            />
            {l}
          </label>
        ))}
      </div>
      {marcadas.length === 0 && (
        <p className="small">
          Si no marcás ninguna, se va a mostrar «{textoDeTerritorio([])}». No significa que atienda todo Pilar.
        </p>
      )}
    </fieldset>
  )
}
