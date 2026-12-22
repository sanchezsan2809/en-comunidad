# ADR 1. Agregar un backend

**Estado:** aceptada (22/12/2026)

## Contexto

En el MVP, las propuestas de corrección quedan en el navegador de quien las escribe. Nadie más las recibe, las revisa ni las publica. El Programa autorizó un sistema con servidor y cuenta con personas para revisar.

## Decisión

Agregar una API con base de datos central. La API valida los permisos y es la única que modifica el directorio.

## Consecuencias

- Se pueden cumplir RF-22 a RF-26: bandeja central, revisión, publicación, historial y roles.
- Aparecen tareas de operación: servidor, respaldo y actualizaciones de seguridad.
- El MVP sigue publicado hasta que la versión nueva cumpla los 21 requerimientos heredados.
