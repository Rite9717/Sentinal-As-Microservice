# syntax=docker/dockerfile:1.7
FROM maven:3.9.11-eclipse-temurin-21-alpine AS build

ARG SERVICE_DIR
WORKDIR /workspace

COPY ${SERVICE_DIR}/pom.xml ./pom.xml
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp dependency:go-offline

COPY ${SERVICE_DIR}/src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp package -DskipTests

FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S -g 10001 sentinal \
    && adduser -S -D -u 10001 -G sentinal -h /home/sentinal sentinal

WORKDIR /app
COPY --from=build --chown=sentinal:sentinal /workspace/target/*.jar /app/application.jar

USER 10001:10001
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/urandom"

ENTRYPOINT ["java", "-jar", "/app/application.jar"]
