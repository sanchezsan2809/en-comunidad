# ADR 10. Entrega continua sin despliegue automático

**Estado:** aceptada (23/12/2026)

## Contexto

La API ya se puede usar, pero todavía no hay un servidor donde publicarla. Hace falta que cada versión de `master` se pueda ejecutar sin instalar Java ni compilar, y que esté probada tal como se va a usar.

## Decisión

Cada merge a `master` publica una imagen Docker en GitHub Container Registry, con las etiquetas `latest` y `sha-<commit corto>`. El jar se compila y prueba una sola vez. La imagen se construye con ese jar, se levanta y se comprueba; se publica esa misma imagen, sin reconstruirla. El despliegue automático se decide cuando haya servidor.

Alternativas descartadas:

- **Desplegar en una plataforma gratuita.** Ata el proyecto a sus límites y agrega un servicio público que mantener antes de tener usuarios.
- **No usar Docker todavía.** Obliga a instalar Java para probar la API y deja para el final los problemas de empaquetado.

## Consecuencias

- Pasar a despliegue continuo es agregar un paso que use una imagen ya publicada.
- Para volver a una versión anterior alcanza con usar su etiqueta `sha-`.
- La imagen solo incluye la demostración ficticia. El directorio real se monta al ejecutarla y nunca se publica.
- Publicar no actualiza ningún servidor: quien usa la imagen tiene que descargar la nueva.
