# ADR 12. La situación consultada no deja rastro

**Estado:** aceptada (31/12/2026)

## Contexto

Un recorrido se consulta cuando algo le pasa a alguien. «Esta escuela consultó por consumo problemático hoy» ya dice demasiado, aunque no nombre a nadie: en una localidad chica alcanza para adivinar de quién se habla. Una dirección web queda en el historial de una computadora compartida, y un registro del servidor lo leen personas que no participan de la situación.

## Decisión

La aplicación responde y se olvida.

- **La consulta es un `POST`** con la situación, la escuela y las respuestas en el cuerpo. No van en la dirección, y la respuesta lleva `Cache-Control: no-store`.
- **No se guarda** en la base, en la sesión ni en el almacenamiento del navegador. Tampoco se cuentan las consultas.
- **No hay texto libre.** Las tres preguntas son opcionales y sus respuestas salen de una lista.
- **Los errores no repiten lo enviado**, y los registros omiten los mensajes de las excepciones.
- **La situación no llega a la base.** Se leen todos los recorridos y se elige en memoria.

Alternativas descartadas:

- **Un `GET` con parámetros.** Es lo habitual para consultar y permitiría compartir el enlace, que es justo lo que se quiere evitar.
- **Contar consultas por situación sin guardar la escuela.** Con pocas escuelas y pocas consultas, la fecha alcanza para relacionarlas.

## Consecuencias

- No se puede compartir una consulta, y al recargar la página se empieza de nuevo.
- No se va a saber qué recorridos se usan más.
- El `POST` pide el token de CSRF aunque no modifique nada.
- El servidor no controla qué registra un intermediario. Sin HTTPS, quien esté en la misma red puede leer la consulta: hace falta antes de publicar la aplicación.
