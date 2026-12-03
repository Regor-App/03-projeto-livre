FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY backend backend
COPY desktop/pom.xml desktop/pom.xml
RUN mvn -B -pl backend -am package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd --system regor && useradd --system --gid regor regor
COPY --from=build /app/backend/target/regor-backend.jar /app/regor-backend.jar
USER regor
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/regor-backend.jar"]
