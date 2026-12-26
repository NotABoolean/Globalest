# Imagen multi-stage del backend Globalest (Java 25 + Spring Boot 4.1.2)
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src src
RUN ./mvnw package -DskipTests -B

FROM eclipse-temurin:25-jre AS runtime
WORKDIR /app

# Usuario sin privilegios y carpeta de subidas dedicada
RUN groupadd --system --gid 10001 globalest \
    && useradd --system --uid 10001 --gid globalest --home /app globalest \
    && mkdir -p /var/lib/globalest/uploads/tour-images \
    && chown -R globalest:globalest /app /var/lib/globalest

COPY --from=build --chown=globalest:globalest /workspace/target/*.jar /app/app.jar

USER globalest
ENV JAVA_OPTS="-XX:+UseG1GC -XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=3 \
    CMD curl -fsS http://127.0.0.1:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
