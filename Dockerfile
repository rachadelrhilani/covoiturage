# --- Étape 1 : Build Maven ---
FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /workspace

# Mise en cache des dépendances Maven (évite de tout retélécharger à chaque modification du code)
COPY pom.xml .
RUN mvn -B dependency:go-offline

# Compilation et packaging de l'application
COPY src ./src
RUN mvn -B -DskipTests package

# --- Étape 2 : Image d'exécution légère ---
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Création d'un utilisateur non-root dédié
RUN addgroup -g 10001 -S appgroup && adduser -u 10001 -S appuser -G appgroup

# Copie de l'artefact généré (.war ou .jar selon votre pom.xml)
COPY --from=build --chown=10001:10001 /workspace/target/covoiturage-api-0.0.1-SNAPSHOT.*ar /app/app.war

USER 10001:10001
EXPOSE 8080

# Laisse JAVA_TOOL_OPTIONS (défini dans compose.yaml) gérer les limites mémoire
ENTRYPOINT ["java", "-jar", "/app/app.war"]