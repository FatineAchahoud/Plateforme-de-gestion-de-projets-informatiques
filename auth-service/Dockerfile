# auth-service (port 8081)
# À construire DEPUIS LA RACINE du dépôt (le pom parent est nécessaire) :
#   docker build -f auth-service/Dockerfile -t auth-service .

# --- Étape 1 : compilation avec Maven et Java 21 ---
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY auth-service/pom.xml auth-service/
COPY auth-service/src auth-service/src
# Le cache garde les dépendances Maven d'une construction à l'autre
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -q -B -f auth-service/pom.xml package -DskipTests

# --- Étape 2 : image légère qui contient seulement Java et le .jar ---
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home appuser
COPY --from=build /app/auth-service/target/auth-service-1.0.0.jar app.jar
USER appuser
EXPOSE 8081
# Les secrets sont donnés au lancement (docker-compose + .env), jamais écrits ici
ENTRYPOINT ["java", "-jar", "app.jar"]
