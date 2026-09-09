# syntax=docker/dockerfile:1

# ---------------------------------------------------------------- build
# The whole multi-module tree is copied in rather than picking modules apart
# for cache layering: this is a 14-module Gradle build, and getting partial
# COPY/cache-layer selection wrong silently (a module missing from a stale
# layer) is a worse failure mode than a slower, always-correct full copy.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY . .
RUN chmod +x gradlew && ./gradlew :app:bootJar -x test --no-daemon
# Spring Boot's Gradle plugin also writes an app-*-plain.jar (classes with no
# dependencies bundled, used when repackaging into something else) alongside
# the real, runnable boot jar. Only one of the two actually runs standalone.
RUN cp $(find app/build/libs -name '*.jar' -not -name '*-plain.jar') /workspace/app.jar

# ---------------------------------------------------------------- run
FROM eclipse-temurin:21-jre AS run
WORKDIR /app
RUN useradd --system --create-home --home-dir /home/appuser appuser
COPY --from=build /workspace/app.jar app.jar
USER appuser
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
