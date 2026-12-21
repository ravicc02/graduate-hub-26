FROM node:24-bookworm-slim AS web
WORKDIR /web
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build
FROM maven:3.9-eclipse-temurin-21 AS java
WORKDIR /build/backend
COPY backend/pom.xml ./
COPY backend/src src
COPY --from=web /web/dist ../frontend/dist
RUN mvn -B -ntp clean package
FROM eclipse-temurin:21-jre-alpine
ARG APP_REVISION=unknown
LABEL org.opencontainers.image.revision=$APP_REVISION
WORKDIR /app
COPY --from=java /build/backend/target/graduate.jar ./
USER 1001
ENTRYPOINT ["java","-Xmx512m","-jar","graduate.jar"]
