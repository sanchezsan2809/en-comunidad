import { AvisoSinDirectorio } from './componentes/AvisoSinDirectorio'
import { Emergencias } from './componentes/Emergencias'
import { Encabezado } from './componentes/Encabezado'
import { Presentacion } from './componentes/Presentacion'
import { useCatalogos } from './useCatalogos'

export function App() {
  const { estado, reintentar } = useCatalogos()
  return (
    <>
      <Encabezado />
      <main>
        <aside aria-label="Buscador de instituciones">
          <Presentacion />
          {estado.tipo === 'error' && <AvisoSinDirectorio mensaje={estado.mensaje} alReintentar={reintentar} />}
          <Emergencias />
        </aside>
        <section className="map-section" aria-label="Mapa de localidades y efectores" />
      </main>
    </>
  )
}
