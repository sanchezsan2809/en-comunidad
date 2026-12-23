# Empaqueta el jar que ya probó `./mvnw verify`. No compila: si falta el jar, la construcción falla.
FROM eclipse-temurin:21-jre

LABEL org.opencontainers.image.source="https://github.com/sanchezsan2809/en-comunidad" \
      org.opencontainers.image.description="API de En Comunidad, con un directorio de demostración ficticio"

RUN useradd --system --uid 10001 --no-create-home --shell /usr/sbin/nologin encomunidad

WORKDIR /app
COPY target/en-comunidad-api.jar app.jar

USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
