# Builds all modules once, then packages one service per image (chosen with --build-arg SERVICE=...).
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre
ARG SERVICE
COPY --from=build /src/${SERVICE}/target/${SERVICE}-1.0.0-all.jar /app/app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
