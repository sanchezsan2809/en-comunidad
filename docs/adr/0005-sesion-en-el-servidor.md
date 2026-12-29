# ADR 5. Sesión en el servidor con cookie, no JWT

**Estado:** aceptada (29/12/2026)

## Contexto

Proponer y revisar necesitan saber quién lo hace. Si se desactiva una cuenta o se le quita un rol, tiene que dejar de poder en ese momento. Hay un solo backend y la web comparte su origen.

## Decisión

Spring Security, con la sesión en PostgreSQL y una cookie `HttpOnly` y `SameSite=Strict`. Vence a las 2 horas sin uso.

- **La sesión guarda solo el `id` de la cuenta.** El rol y el estado se leen en cada pedido.
- **Desactivar, cambiar el rol o cambiar la clave borra las sesiones** en la misma transacción: o pasan las dos cosas o ninguna.
- **Todo está cerrado por defecto.** Hay una lista de rutas abiertas, y una que no figura se rechaza hasta para administración.
- **Contra CSRF**, la web repite en una cabecera el valor de una cookie. Se lo entrega solo `GET /sesion`: la configuración de Spring para aplicaciones de una sola página lo entrega en cada respuesta, y varios pedidos a la vez se lo pisaban.
- **Un ingreso fallido responde siempre lo mismo**, y compara un hash aunque el correo no exista, para tardar parecido.
- **Las claves** tienen al menos 12 caracteres y se guardan con bcrypt. Las que genera el sistema, y la de la primera cuenta, son temporales.

Alternativas descartadas:

- **JWT.** Sirve para varios servicios que no comparten estado. Acá obligaría a guardar una lista de revocados, que es una sesión con más pasos, y a dejar el token al alcance de la página.
- **Sesión en memoria.** Se pierde al reiniciar.
- **Ingreso con Google u otro proveedor.** Evita guardar claves, pero ata el sistema a un tercero y a las cuentas personales de cada quien.
- **Argon2.** Resiste mejor un ataque con placas de video, pero suma una dependencia. El hash guardado dice su algoritmo, así que se puede cambiar.

## Consecuencias

- Cada pedido con cuenta consulta la base.
- Sin HTTPS, la clave y la cookie viajan sin cifrar. Es obligatorio antes de publicar en internet, igual que limitar los intentos de ingreso.
- No hay recuperación de clave: administración genera otra.
