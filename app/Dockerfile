# Image Java 21
FROM eclipse-temurin:21-jre

# Répertoire de travail
WORKDIR /app

# Copier le JAR généré par Maven
COPY target/*.jar app.jar

# Port de l'application
EXPOSE 8080

# Configuration par défaut
ARG APP_VERSION=v1
ENV APP_VERSION=${APP_VERSION}
ENV SERVER_PORT=8080

# Démarrer Spring Boot
ENTRYPOINT ["java", "-jar", "app.jar"]