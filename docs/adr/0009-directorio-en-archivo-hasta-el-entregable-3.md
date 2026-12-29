# ADR 9. Directorio en un archivo hasta el entregable 3

**Estado:** reemplazada por el [ADR 4](0004-postgresql-sin-postgis.md) (29/12/2026). Aceptada el 23/12/2026. El [ADR 11](0011-publicar-solo-contactos-institucionales.md) suma los contactos institucionales al archivo.

## Contexto

El entregable 1 publica una API de solo lectura. La base de datos central (ADR 1) hace falta cuando haya cuentas, propuestas y revisión, y eso llega en el entregable 3. El directorio tiene 366 fichas y hoy se actualiza a mano. El repositorio es público y los datos reales incluyen contactos de personas.

## Decisión

Leer el directorio de un archivo JSON al arrancar y tenerlo en memoria. Los controladores dependen de la interfaz `Directorio`; `DirectorioEnArchivo` es su primera implementación y PostgreSQL será la segunda. El archivo se genera desde los datos del MVP con una lista explícita de campos, sin contactos. El repositorio solo incluye una demostración ficticia; el directorio real se indica con una variable de entorno.

Se descartó agregar PostgreSQL ahora: suma operación, migraciones y respaldo sin que ninguna función del entregable 1 los use.

## Consecuencias

- La API se puede probar y publicar sin instalar una base de datos.
- Si el archivo tiene un error, la aplicación no arranca y dice qué institución y qué campo corregir. También rechaza campos que no espera, como un teléfono.
- Para actualizar los datos hay que generar el archivo de nuevo y reiniciar.
- Los `id` son la posición de la ficha en los datos del MVP. En el entregable 3 pasan a ser UUID, por eso la API los documenta como una cadena opaca.
