# ADR 4. PostgreSQL sin PostGIS, con Flyway

**Estado:** aceptada (29/12/2026). Reemplaza al [ADR 9](0009-directorio-en-archivo-hasta-el-entregable-3.md).

## Contexto

Un archivo en memoria no alcanza para corregir el directorio: hace falta guardar cambios, no perder ninguno si dos personas revisan a la vez y conservar el historial. El directorio tiene 366 fichas y la única cuenta geográfica es la distancia en línea recta.

## Decisión

PostgreSQL, con el esquema versionado en Flyway. Hibernate solo comprueba que coincida. La distancia se sigue calculando en el dominio y los perímetros se guardan para dibujarlos.

- Las reglas que la base puede cuidar están en la base: referencias, coordenadas completas, valores permitidos y fuentes sin repetir.
- Las entidades de persistencia van aparte del dominio y una consulta por tabla arma todas las fichas. La cantidad de consultas no depende de cuántas haya.
- El archivo pasa a ser la carga inicial: se lee una sola vez, con la base vacía y en una transacción.
- Ni la API ni la base registran el valor que causó un error, porque puede ser un dato personal.

Alternativas descartadas:

- **PostGIS.** Resuelve búsquedas geográficas sobre volúmenes que no tenemos y pide una imagen propia. Se puede sumar después sin cambiar el dominio.
- **SQLite.** Es más simple de operar, pero admite una sola escritura a la vez y sus restricciones son más débiles.
- **Caché de las fichas.** Con 366, leerlas y responder el listado lleva unos 60 ms. No hace falta.

## Consecuencias

- Hay una base que operar y respaldar.
- `./mvnw verify` necesita Docker: las pruebas usan un PostgreSQL real.
- Cambiar el archivo ya no actualiza el directorio. Hay que vaciar la base y cargarlo de nuevo.
- Sin los mensajes, encontrar la causa de un error lleva más trabajo: quedan el tipo, el SQLSTATE y la traza.
