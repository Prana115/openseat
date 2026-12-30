FROM node:22-alpine AS web
WORKDIR /web
COPY web/package.json web/package-lock.json ./
RUN npm ci
COPY web/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS server
WORKDIR /server
COPY server/pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY server/src ./src
COPY --from=web /web/dist ./src/main/resources/static
# Tests need Docker for PostgreSQL, so CI runs them before this image is built.
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN adduser -D app
USER app
COPY --from=server /server/target/openseat.jar /app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app.jar"]
