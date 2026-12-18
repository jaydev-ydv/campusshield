# Stage 1: Build the Spring Boot fat JAR with Java 21
FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /app

COPY .mvn/ .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B dependency:resolve

COPY src ./src
RUN ./mvnw -B clean package -DskipTests

# Stage 2: Lightweight non-root JRE runtime for Render
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

RUN groupadd --system campusshield && useradd --system --gid campusshield campusshield
COPY --from=build /app/target/campusshield-backend-0.1.0.jar app.jar
RUN chown campusshield:campusshield app.jar

USER campusshield

# Render injects PORT at runtime (mapped in application.properties via server.port=${PORT:${SERVER_PORT:8080}})
EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
