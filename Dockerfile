# syntax=docker/dockerfile:1

# ==============================================================================
# Stage 1: Build Spring Boot Fat JAR
# ==============================================================================
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /build

COPY .mvn ./.mvn
COPY mvnw pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw

# Pre-fetch Maven dependencies using BuildKit cache mount
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -q dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B package -DskipTests \
    && find target -maxdepth 1 -type f -name '*.jar' ! -name '*.original' -exec cp {} /build/app.jar \;

# ==============================================================================
# Stage 2: Minimal Non-Root Runtime Image
# ==============================================================================
FROM eclipse-temurin:21-jre-alpine

LABEL org.opencontainers.image.title="BookHub API" \
      org.opencontainers.image.description="Spring Boot 4 / Java 21 REST API for BookHub online bookstore"

RUN apk add --no-cache tzdata curl

ENV TZ=Asia/Ho_Chi_Minh \
    JAVA_OPTS="-XX:InitialRAMPercentage=25.0 -XX:MaxRAMPercentage=75.0 -XX:+UseG1GC -XX:+ExitOnOutOfMemoryError"

WORKDIR /app

# Fixed UID/GID (10001) so host bind mounts (/opt/bookhub-api/.env, uploads, logs) have predictable ownership
RUN addgroup -g 10001 -S appgroup \
    && adduser -u 10001 -S appuser -G appgroup \
    && mkdir -p /app/uploads /app/logs \
    && chown -R 10001:10001 /app

COPY --from=builder --chown=10001:10001 /build/app.jar /app/app.jar

USER 10001:10001

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD curl -fsS http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1

STOPSIGNAL SIGTERM

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
