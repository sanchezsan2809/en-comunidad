# ADR 15. Los recorridos son datos versionados

**Estado:** aceptada (31/12/2026)

## Contexto

Un recorrido resume lo que una guía provincial indica ante una situación. La guía se actualiza, cada paso necesita que el Programa lo valide y lo que corresponde depende de la escuela. Una escuela que actúa según un paso tiene que poder saber de dónde salió y quién lo validó.

## Decisión

- **Los pasos son datos.** Cada uno tiene su página, su condición y la función a la que hay que recurrir, nunca una institución. Quién la cumple se resuelve en cada consulta contra el directorio.
- **Cada recorrido tiene versión y estado:** `BORRADOR`, `PUBLICADO` o `RETIRADO`. Solo puede haber uno publicado por situación.
- **Publicar exige el cargo de quien lo validó y la fecha.** Un cargo y no un nombre.
- **Lo que ya no es borrador no se edita:** se hace otra versión. Lo cuidan el dominio y la base.
- **Un borrador lo ven solo quienes revisan.** Para el resto no existe.
- **El contenido inicial viene en un archivo** y se carga como borrador en cada arranque, si esa versión no está. Nunca pisa lo que haya.

Alternativas descartadas:

- **Escribir los pasos en el código.** Es más simple, pero corregir una frase pediría programar y publicar otra versión de la aplicación, y no quedaría quién la validó.
- **Mostrar los borradores a todos, con un aviso.** Ante una urgencia nadie lee el aviso.
- **Un motor de reglas.** Con tres condiciones posibles alcanza una comparación.

## Consecuencias

- Hasta que se publique la primera versión, quien no tiene cuenta no ve ningún recorrido.
- Corregir una palabra de uno publicado pide otra versión y otra validación.
- El nombre y la aclaración de una situación no tienen versión: cambian para todas.
- Una condición nueva, como el nivel educativo, sí pide cambiar el código.
- Si el archivo tiene un error, la API no arranca e indica cuál.
