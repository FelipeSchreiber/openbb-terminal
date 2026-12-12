FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B package

FROM eclipse-temurin:21-jre
RUN groupadd --system terminal && useradd --system --gid terminal terminal
WORKDIR /app
COPY --from=build --chown=terminal:terminal /workspace/target/quarkus-app/ ./
USER terminal
ENV QUARKUS_HTTP_HOST=0.0.0.0
EXPOSE 8080
CMD ["java", "-jar", "quarkus-run.jar"]
