import { useState } from 'react'
import type { Usuario } from '../api/cliente'
import { useSesion } from '../sesion'
import { Dialogo } from './Dialogo'
import { Campo, Formulario } from './Formulario'

export function CambioDeClave({ usuario, alCerrar }: { usuario: Usuario; alCerrar: () => void }) {
  const { cambiarClave } = useSesion()
  const [actual, setActual] = useState('')
  const [nueva, setNueva] = useState('')

  return (
    <Dialogo titulo="Cambiar la clave" alCerrar={alCerrar}>
      {usuario.debeCambiarClave && (
        <p className="aviso">Tu clave es temporal. Hasta cambiarla, podés consultar pero no hacer nada más con la cuenta.</p>
      )}
      <Formulario boton="Cambiar la clave" alEnviar={() => cambiarClave(actual, nueva)}>
        {/* Para que el gestor de claves sepa de qué cuenta es. */}
        <input type="hidden" autoComplete="username" value={usuario.correo} readOnly />
        <Campo
          etiqueta={usuario.debeCambiarClave ? 'Clave temporal' : 'Clave actual'}
          type="password"
          autoComplete="current-password"
          required
          value={actual}
          alEscribir={setActual}
        />
        <Campo
          etiqueta="Clave nueva"
          ayuda="Al menos 12 caracteres. Una frase es más fácil de recordar que una mezcla de símbolos."
          type="password"
          autoComplete="new-password"
          minLength={12}
          required
          value={nueva}
          alEscribir={setNueva}
        />
      </Formulario>
    </Dialogo>
  )
}
