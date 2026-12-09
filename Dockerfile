# Production image for the quizlet-fake API.
#
# Build (repo root):   docker build -t quizlet-api:latest .
# Ship to VPS:         docker save quizlet-api:latest | gzip > quizlet-api.tar.gz
#                      (scp + docker load on the server — see docs/DEPLOYMENT.md §10)
#
# Two stages: full JDK + Gradle for the build, JRE-only for runtime.
# Runtime tag is the jammy (Ubuntu) multi-arch variant — the alpine variant
# of temurin 17 has no arm64 manifest, which breaks builds on Apple Silicon.
# Runs as a non-root user.

# ---- Build stage ----
FROM gradle:8.10-jdk17 AS build
WORKDIR /workspace
COPY build.gradle settings.gradle ./
COPY gradle ./gradle
# Pre-fetch dependencies so source edits don't invalidate the dependency cache
RUN gradle dependencies --no-daemon || true
COPY src ./src
RUN gradle bootJar --no-daemon

# ---- Runtime stage ----
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
RUN groupadd -r spring && useradd -r -g spring spring
COPY --from=build /workspace/build/libs/*.jar app.jar
USER spring
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
