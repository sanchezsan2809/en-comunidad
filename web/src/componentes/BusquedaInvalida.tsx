import type { ErrorDeApi } from '../api/cliente'

interface Props {
  error: ErrorDeApi
  alVerSuLocalidad: () => void
  alEmpezarDeNuevo: () => void
}

/** La búsqueda de la URL no se puede resolver: suele ser un enlace viejo o mal copiado. */
export function BusquedaInvalida({ error, alVerSuLocalidad, alEmpezarDeNuevo }: Props) {
  return (
    <div className="aviso" role="alert">
      <p>{mensaje(error)}</p>
      <div className="popup-actions">
        {error.codigo === 'sede-sin-coordenadas' && (
          <button type="button" className="save-effector" onClick={alVerSuLocalidad}>
            Ver su localidad
          </button>
        )}
        <button type="button" className="save-effector" onClick={alEmpezarDeNuevo}>
          Empezar de nuevo
        </button>
      </div>
    </div>
  )
}

function mensaje({ codigo, message }: ErrorDeApi): string {
  switch (codigo) {
    case 'parametro-invalido':
      return 'Este enlace tiene un filtro que no existe o que ya no está disponible.'
    case 'institucion-inexistente':
      return 'La institución de este enlace no está en el directorio.'
    case 'sede-sin-coordenadas':
      return 'Todavía no se confirmó la sede de esta institución, así que no se pueden calcular los 5 km.'
    default:
      return message
  }
}
