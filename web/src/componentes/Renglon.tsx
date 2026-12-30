/** Una línea de una lista `<dl className="facts">`. */
export function Renglon({ nombre, valor }: { nombre: string; valor: string }) {
  return (
    <div>
      <dt>{nombre}:</dt> <dd>{valor}</dd>
    </div>
  )
}
