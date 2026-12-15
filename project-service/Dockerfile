# Multi-stage Dockerfile for project-service (port 8082)
# Build from repository root:
#   docker build -f project-service/Dockerfile -t gestion-projets/project-service:1.0.0 .

FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /workspace

# Copy parent POM and module POM first to maximize Docker layer caching
COPY pom.xml ./
COPY project-service/pom.xml ./project-service/

RUN mvn -q -B -f project-service/pom.xml dependency:go-offline

COPY project-service/src ./project-service/src
RUN mvn -q -B -f project-service/pom.xml package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

COPY --from=builder /workspace/project-service/target/project-service-*.jar app.jar

EXPOSE 8082

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
  CMD wget -qO- http://localhost:8082/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
