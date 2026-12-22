# GitTasker - multi-stage build (Render / Railway / any Docker host)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY generated-spring/pom.xml pom.xml
RUN mvn -B -q dependency:go-offline
COPY generated-spring/src src
RUN mvn -B -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home gittasker
COPY --from=build /build/target/gittasker-0.0.1-SNAPSHOT.jar app.jar
USER gittasker
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
