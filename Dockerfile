# syntax=docker/dockerfile:1

# ---- build stage ----
# The Gradle image already contains the same Gradle version the wrapper pins,
# so the image build does not need to download a distribution.
FROM gradle:8.14.3-jdk21 AS build
WORKDIR /workspace

# Resolve dependencies first so they are cached between builds.
COPY settings.gradle.kts build.gradle.kts ./
RUN gradle --no-daemon dependencies > /dev/null

COPY src src
RUN gradle --no-daemon bootJar

# ---- runtime stage ----
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --no-create-home wallet
WORKDIR /app
COPY --from=build /workspace/build/libs/*.jar app.jar
USER wallet
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
