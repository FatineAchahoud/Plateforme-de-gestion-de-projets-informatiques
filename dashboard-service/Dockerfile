# dashboard-service (port 8084) - partie de Hafsa
# À construire DEPUIS LA RACINE du dépôt (le pom parent est nécessaire) :
#   docker build -f dashboard-service/Dockerfile -t dashboard-service .

# --- Étape 1 : compilation avec Maven et Java 21 ---
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY dashboard-service/pom.xml dashboard-service/
# Télécharge les dépendances une seule fois (mises en cache tant que les pom.xml ne changent pas)
RUN mvn -q -B -f dashboard-service/pom.xml dependency:go-offline
COPY dashboard-service/src dashboard-service/src
RUN mvn -q -B -f dashboard-service/pom.xml package -DskipTests

# --- Étape 2 : image légère qui contient seulement Java et le .jar ---
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home appuser
COPY --from=build /app/dashboard-service/target/dashboard-service-1.0.0.jar app.jar
USER appuser
EXPOSE 8084
# Les secrets (JWT_SECRET, DB_PASSWORD...) sont donnés au lancement avec -e, jamais écrits ici
ENTRYPOINT ["java", "-jar", "app.jar"]
