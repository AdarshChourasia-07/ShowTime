# syntax=docker/dockerfile:1
# One Dockerfile for every Spring Boot service. docker-compose passes MODULE (e.g. catalog-service).

FROM maven:3.9-eclipse-temurin-25 AS build
ARG MODULE
WORKDIR /src
COPY pom.xml .
COPY libs libs
COPY services services
# The Maven cache is shared between builds (and locked, so parallel builds don't corrupt it):
# dependencies download once, later builds take seconds.
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    mvn -B -q -DskipTests -pl services/${MODULE} -am package

FROM eclipse-temurin:25-jre
ARG MODULE
WORKDIR /app
COPY --from=build /src/services/${MODULE}/target/${MODULE}-*.jar app.jar
ENV JAVA_OPTS="-Xmx256m -XX:+UseSerialGC -Duser.timezone=UTC"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
