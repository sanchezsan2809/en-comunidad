# ADR 7. Identificadores UUID, con el número del MVP guardado

**Estado:** aceptada (29/12/2026)

## Contexto

El `id` de cada ficha era su posición en los datos del MVP. Con propuestas e historial que la señalan, reordenar o borrar no puede cambiar a quién se refieren. «Mi red» y los enlaces compartidos también guardan ese `id`.

## Decisión

Las instituciones, las sedes, las atenciones, los datos, las coberturas y las fuentes se identifican con un UUID.

El de las fichas que vienen del MVP se deriva de su número (UUID versión 3), así que volver a cargar el directorio da los mismos. Las altas nuevas y todo lo demás usan uno aleatorio. El número se guarda para rastrear cada ficha hasta su origen, y no se publica.

Los catálogos (localidades, tipos, funciones y recurseros) usan su nombre o su código: son estables y hacen legible la base.

Alternativas descartadas:

- **Número autoincremental.** Volver a cargar cambiaría los identificadores, y revela cuántas fichas hay.
- **UUID aleatorio también para el MVP.** Cada recarga rompería los enlaces y «Mi red».

## Consecuencias

- Los enlaces con el número anterior dejan de servir. «Mi red» se actualiza sola, por nombre, localidad y tipo.
- El identificador se mantiene mientras no cambie el orden de las fichas en los datos del MVP.
- Una columna más por ficha.
