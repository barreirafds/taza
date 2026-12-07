# Builds the API jar. It does not embed Stripe, Apple, or Google secrets.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY services/backend/pom.xml services/backend/pom.xml
COPY services/backend/src services/backend/src
RUN mvn -B -f services/backend/pom.xml -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/services/backend/target/taza-backend-0.1.0.jar app.jar
EXPOSE 8080
USER 65532
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
