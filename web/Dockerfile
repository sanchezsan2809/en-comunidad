# Empaqueta el build que ya probó la CI. No compila: si falta `dist`, la construcción falla.
FROM caddy:2-alpine

LABEL org.opencontainers.image.source="https://github.com/sanchezsan2809/en-comunidad" \
      org.opencontainers.image.description="Web de En Comunidad. Reenvía /api al servicio api"

# Caddy trae permiso para usar puertos menores a 1024. Acá escucha en el 8080 y, sin privilegios, ese permiso le impide arrancar.
RUN setcap -r /usr/bin/caddy

COPY Caddyfile /etc/caddy/Caddyfile
COPY dist /srv

USER 10001:10001
EXPOSE 8080
