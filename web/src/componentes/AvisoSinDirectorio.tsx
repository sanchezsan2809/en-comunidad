interface Props {
  mensaje: string
  alReintentar: () => void
}

export function AvisoSinDirectorio({ mensaje, alReintentar }: Props) {
  return (
    <div className="aviso" role="alert">
      <p>
        <strong>{mensaje}</strong> Los teléfonos de emergencia siguen disponibles acá abajo.
      </p>
      <button type="button" className="save-effector" onClick={alReintentar}>
        Volver a intentar
      </button>
    </div>
  )
}
