# Multi-stage build, based on Dockerfile.template.
# Only change vs. the template: Stage 1 uses the official Maven image instead of ./mvnw,
# so the build works without a committed Maven wrapper.

# ── Stage 1: Build ──────────────────────────────────────────────────────────
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder

WORKDIR /app

# Copy pom first so dependency downloads are cached in their own layer
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline

# Copy source and build
COPY src/ src/
RUN mvn -B -q package -DskipTests

# ── Stage 2: Runtime ─────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

# Run as a non-root user
RUN addgroup -S app && adduser -S app -G app
USER app

COPY --from=builder /app/target/*.jar app.jar

EXPOSE 4110

ENTRYPOINT ["java", "-jar", "app.jar"]
