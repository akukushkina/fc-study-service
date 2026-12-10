FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

COPY pom.xml ./
RUN mvn dependency:go-offline

COPY src ./src
RUN mvn package -DskipTests

FROM eclipse-temurin:21-jre-alpine
# OS package fixes released after the base image was built (busybox and others).
RUN apk upgrade --no-cache
WORKDIR /app

# Fixed ids, the same as runAsUser/runAsGroup in the Kubernetes manifests.
RUN addgroup -S -g 10001 spring && adduser -S -u 10001 -G spring spring
USER spring:spring

COPY --from=build /app/target/*.jar app.jar

# OpenTelemetry Java agent: traces, metrics and trace ids in the logs, with no change to the code.
# It is switched off here; set OTEL_SDK_DISABLED=false and OTEL_EXPORTER_OTLP_ENDPOINT (and OTEL_SERVICE_NAME) to use it.
ARG OTEL_AGENT_VERSION=2.28.1
ADD --chmod=755 https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/download/v${OTEL_AGENT_VERSION}/opentelemetry-javaagent.jar /otel/opentelemetry-javaagent.jar
ENV OTEL_SDK_DISABLED=true \
    JAVA_TOOL_OPTIONS="-javaagent:/otel/opentelemetry-javaagent.jar -XX:MaxRAMPercentage=75.0"

EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]