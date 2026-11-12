# Multi-stage build, based on Dockerfile.template.
# Only change vs. the template: Stage 1 uses the official Maven image instead of ./mvnw,
# so the build works without a committed Maven wrapper.


# Stage 1: Build
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder

WORKDIR /app

# Copy pom.xml
COPY pom.xml ./

# Download dependencies
RUN mvn -B -q dependency:go-offline

# Copy source code
COPY src/ src/

# Build application
RUN mvn -B -q clean package -DskipTests

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

# Create non-root user
RUN addgroup -S app && adduser -S app -G app

USER app

# Copy executable JAR
COPY --from=builder /app/target/*.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
