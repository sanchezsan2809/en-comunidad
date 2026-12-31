/** @param alConsultarRecorrido falta si no hay ninguno para ver */
export function Presentacion({ alConsultarRecorrido }: { alConsultarRecorrido?: (() => void) | undefined }) {
  return (
    <section className="intro">
      <span className="eyebrow">ARTICULACIÓN TERRITORIAL</span>
      {/* El espacio separa las dos frases en el celular, donde el salto de línea no se muestra. */}
      <h1>
        Una institución. <br />
        Su red cercana.
      </h1>
      <p>Buscá por institución o necesidad y prepará tu red de articulación.</p>
      {alConsultarRecorrido && (
        <button type="button" className="principal" onClick={alConsultarRecorrido}>
          Qué hacer ante una situación
        </button>
      )}
    </section>
  )
}
