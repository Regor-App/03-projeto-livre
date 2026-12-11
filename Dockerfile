FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY src/backend src/backend
COPY resources/backend resources/backend
RUN mvn -B -f src/backend/pom.xml clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd --system regor && useradd --system --gid regor regor
COPY --from=build /app/src/backend/target/regor-backend.jar /app/regor-backend.jar
USER regor
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/regor-backend.jar"]
