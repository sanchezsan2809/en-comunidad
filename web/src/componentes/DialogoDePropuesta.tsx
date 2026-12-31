import { useEffect, useRef, useState } from 'react'
import type { Catalogos } from '../api/cliente'
import { useSesion } from '../sesion'
import { Dialogo } from './Dialogo'
import { FormularioDePropuesta, type Tema } from './FormularioDePropuesta'

interface Props {
  tema: Tema
  catalogos: Catalogos | null
  alEnviar: () => void
  alVerPropuestas: () => void
  alCerrar: () => void
}

const TITULOS: Record<Tema['clase'], string> = {
  ALTA: 'Proponer una institución',
  CORRECCION: 'Proponer una corrección',
  AVISO: 'Avisar que no funciona',
  COBERTURA: 'Proponer un cambio de función',
}

export function DialogoDePropuesta({ tema, catalogos, alEnviar, alVerPropuestas, alCerrar }: Props) {
  const { usuario, pedirIngreso } = useSesion()
  const [enviada, setEnviada] = useState(false)

  return (
    <Dialogo titulo={TITULOS[tema.clase]} alCerrar={alCerrar}>
      {(tema.clase === 'CORRECCION' || tema.clase === 'COBERTURA') && !enviada && <p>{tema.ficha.institucion.nombre}</p>}
      {enviada ? (
        <Recibida alVerPropuestas={alVerPropuestas} alCerrar={alCerrar} />
      ) : // Si la sesión vence, `usuario` no cambia: el formulario sigue ahí, con lo escrito.
      usuario ? (
        <FormularioDePropuesta
          tema={tema}
          catalogos={catalogos}
          alEnviar={() => {
            setEnviada(true)
            alEnviar()
          }}
        />
      ) : (
        <>
          <p>Para proponer un cambio hay que ingresar con una cuenta. Para consultar no hace falta.</p>
          <button type="button" className="principal" onClick={pedirIngreso}>
            Ingresar para continuar
          </button>
        </>
      )}
    </Dialogo>
  )
}

function Recibida({ alVerPropuestas, alCerrar }: { alVerPropuestas: () => void; alCerrar: () => void }) {
  const mensaje = useRef<HTMLDivElement>(null)

  useEffect(() => {
    mensaje.current?.focus()
  }, [])

  return (
    <div ref={mensaje} tabIndex={-1} role="group" aria-label="Propuesta recibida">
      <p>
        <strong>Recibimos tu propuesta. Todavía no se publicó.</strong>
      </p>
      <p>Primero la revisa otra persona. Mientras tanto, el directorio sigue igual.</p>
      <div className="popup-actions">
        <button type="button" className="save-effector" onClick={alVerPropuestas}>
          Ver mis propuestas
        </button>
        <button type="button" className="save-effector" onClick={alCerrar}>
          Listo
        </button>
      </div>
    </div>
  )
}
