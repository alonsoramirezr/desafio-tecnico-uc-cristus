# Imagen de cualquiera de los dos programas, compilada dentro de Docker (spec.md, D68).
# Uso: docker build --build-arg MODULO=servicio-urgencia .   (o MODULO=simulador-camas)

FROM eclipse-temurin:21-jdk AS construccion
ARG MODULO
WORKDIR /fuente
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
COPY servicio-urgencia/build.gradle.kts servicio-urgencia/
COPY simulador-camas/build.gradle.kts simulador-camas/
COPY ${MODULO}/src/main ${MODULO}/src/main
# Las dependencias quedan en caché entre construcciones.
RUN --mount=type=cache,target=/root/.gradle ./gradlew :${MODULO}:bootJar --no-daemon --quiet \
    && cp ${MODULO}/build/libs/${MODULO}.jar /app.jar

FROM eclipse-temurin:21-jre
# El programa no corre como root, y solo puede escribir en datos/ (archivo del simulador, D53).
RUN useradd --system --create-home urgencia \
    && mkdir -p /app/datos \
    && chown urgencia /app/datos
WORKDIR /app
COPY --from=construccion /app.jar app.jar
USER urgencia
ENTRYPOINT ["java", "-jar", "app.jar"]
