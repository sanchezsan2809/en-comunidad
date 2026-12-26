# ADR 11. Publicar solo contactos institucionales y filtrarlos al exportar

**Estado:** aceptada (26/12/2026). Actualiza la parte del ADR 9 que deja al archivo sin contactos.

## Contexto

El entregable 2 publica contactos. El directorio real mezcla teléfonos de instituciones con nombres y celulares de personas, a veces en el mismo campo, y los textos libres también pueden nombrarlas. Todavía no está definido qué contactos con nombre propio se pueden mostrar.

## Decisión

Publicar solo los contactos institucionales. El exportador admite lo que reconoce (fijos de Pilar, 0800, líneas cortas, correos de un área o de la institución y un vocabulario conocido) y deja afuera todo lo demás. Lo excluido no llega al archivo ni a la API. Los errores de clasificación se corrigen a mano en un archivo de decisiones que Git ignora.

Alternativas descartadas:

- **Detectar nombres con una lista de nombres.** Lo que no está en la lista se publica.
- **Filtrar en la API.** Los datos de personas llegarían al servidor, a su memoria y a sus registros.
- **Corregir los datos de origen.** Las correcciones se pierden con la siguiente versión del MVP.

## Consecuencias

- Un error de la lista oculta un contacto, no lo expone.
- Alguien tiene que revisar los pendientes, y al principio son muchos.
- Queda un riesgo: un nombre escrito en minúscula dentro de un texto libre no se detecta.
- Si el Programa autoriza publicar contactos con nombre, cambian las reglas del exportador y no la API.
