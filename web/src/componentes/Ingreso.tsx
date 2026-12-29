import { useState } from 'react'
import { useSesion } from '../sesion'
import { Dialogo } from './Dialogo'
import { Campo, Formulario } from './Formulario'

export function Ingreso({ vencida, alCerrar }: { vencida: boolean; alCerrar: () => void }) {
  const { ingresar } = useSesion()
  const [correo, setCorreo] = useState('')
  const [clave, setClave] = useState('')

  return (
    <Dialogo titulo="Ingresar" alCerrar={alCerrar}>
      {vencida ? (
        <p className="aviso" role="alert">
          Tu sesión venció o se cerró. Lo que escribiste sigue acá: ingresá y volvé a enviarlo.
        </p>
      ) : (
        <p>Para consultar el directorio no hace falta una cuenta. Las crea quien administra el sitio.</p>
      )}
      <Formulario boton="Ingresar" alEnviar={() => ingresar(correo, clave)}>
        <Campo etiqueta="Correo" type="email" autoComplete="username" required value={correo} alEscribir={setCorreo} />
        <Campo
          etiqueta="Clave"
          type="password"
          autoComplete="current-password"
          required
          value={clave}
          alEscribir={setClave}
        />
      </Formulario>
    </Dialogo>
  )
}
