# Whole system in one image: web page + backend. Build from the project root:  docker compose --profile full up -d --build
# Tests are NOT run here (they need a database). Run them before building.

# ---- 1. Build the web page ----
FROM node:20-alpine AS frontend
WORKDIR /build/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# ---- 2. Build the backend and put the compiled page inside it ----
FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /build
COPY backend/pom.xml ./
COPY ../../../Downloads/foodbridge-version9/backend/src ./src
COPY --from=frontend /build/frontend/dist/ ./src/main/resources/static/
RUN mvn -B -q -DskipTests package

# ---- 3. Run ----
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=backend /build/target/foodbridge-backend-0.1.0.jar /app/app.jar
USER app
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
