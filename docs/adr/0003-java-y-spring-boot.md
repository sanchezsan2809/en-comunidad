# ADR 3. Java 21 y Spring Boot

**Estado:** aceptada (22/12/2026)

## Contexto

El backend necesita seguridad, persistencia, transacciones y pruebas. El desarrollador ya usó Spring Boot en otro proyecto. Node.js con Express también cubría la necesidad.

## Decisión

Usar Java 21 y Spring Boot. El paquete de dominio (`ar.encomunidad.red`) se escribe en Java puro y no importa clases de Spring.

## Consecuencias

- Las reglas se prueban sin levantar el servidor ni la base.
- El tiempo de aprendizaje se reserva para lo que es nuevo en el proyecto.
- Consume más memoria que Node.js, algo aceptable para un solo servidor.
