// Escritos acá, y no en la API, para que se vean aunque el directorio no responda (RF-14, RNF-03).
const TELEFONOS = [
  { numero: '107', servicio: 'SAME / Ambulancia' },
  { numero: '100', servicio: 'Bomberos' },
  { numero: '911', servicio: 'Seguridad / Policía' },
  { numero: '103', servicio: 'Defensa Civil' },
]

/** @param primero en un recorrido, dice que es lo primero que hay que hacer */
export function Emergencias({ primero = false }: { primero?: boolean }) {
  return (
    <section className="emergency-section" aria-label="Contactos de emergencia">
      <h2>{primero ? 'Si hay riesgo de vida, llamá primero' : 'Emergencias · acceso directo'}</h2>
      <div className="emergency-phones">
        {TELEFONOS.map(({ numero, servicio }) => (
          <a key={numero} href={`tel:${numero}`}>
            <strong>{numero}</strong>
            <span>{servicio}</span>
          </a>
        ))}
      </div>
      <p>
        {!primero && 'Disponibles desde cualquier filtro. '}
        Ante una emergencia, llamá a la línea correspondiente; la sede más cercana
        no determina el despacho.
      </p>
      <a className="small" href="https://pilar.gov.ar/seguridad/app-alertas/" target="_blank" rel="noopener">
        Contactos publicados por el Municipio ↗
      </a>
    </section>
  )
}
