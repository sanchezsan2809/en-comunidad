# ADR 2. Monolito modular

**Estado:** aceptada (29/12/2026)

## Contexto

El entregable 3 suma propuestas, cuentas e historial al directorio. Aprobar una propuesta cambia su estado, modifica una ficha y registra el cambio: o pasan las tres cosas o ninguna. Desarrolla una sola persona y hay un solo servidor.

## Decisión

Una sola aplicación, dividida en módulos por paquete: `red`, `directorio` y `web` hoy; `propuestas`, `cuentas` y `auditoria` después. Los límites los comprueba ArchUnit en cada compilación:

- `red` no depende de nada, y el dominio del directorio, solo de `red`. Ninguno usa Spring ni JPA.
- No hay ciclos entre módulos.
- La web no conoce la base de datos.

Alternativas descartadas:

- **Microservicios.** Publicar cruzaría tres servicios y necesitaría una transacción distribuida, además de más despliegues y más puntos de falla.
- **Módulos de Maven.** Separan más, pero agregan configuración sin que haya equipos ni entregas separadas.

## Consecuencias

- Publicar y registrar entran en una transacción de la base.
- No se puede escalar una parte sola.
- Un límite que ArchUnit no describe se puede cruzar sin aviso.
