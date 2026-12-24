# ADR 6. React con TypeScript

**Estado:** aceptada (24/12/2026)

## Contexto

El MVP arma la pantalla con textos de HTML y variables globales. Funciona, pero cada cambio obliga a actualizar a mano el listado, el mapa y los filtros, y no hay forma de saber si la web y la API siguen hablando el mismo idioma. Lo desarrolla una sola persona y lo usan equipos de escuelas, muchas veces desde el celular.

## Decisión

Hacer la web con React y TypeScript estricto, sobre Vite. Los tipos de la API se generan desde su contrato OpenAPI y la CI falla si no están al día. El diseño sigue siendo el del MVP, con su hoja de estilos como punto de partida y sin biblioteca de componentes.

Alternativas descartadas:

- **Seguir sin framework.** Evita dependencias, pero mantiene el problema de sincronizar la pantalla a mano.
- **Next.js.** Agrega un servidor propio que no hace falta: el directorio ya lo sirve la API y no se busca aparecer en buscadores.

## Consecuencias

- El listado, el mapa y los filtros salen del mismo estado.
- Si un campo de la API cambia o puede ser `null`, el error aparece al compilar y no en la pantalla.
- La web se publica como archivos estáticos.
- Se suma un segundo ecosistema de dependencias para mantener. Dependabot lo revisa cada semana.
- TypeScript queda en 5.9 hasta que `openapi-typescript` y `typescript-eslint` admitan una versión mayor.
