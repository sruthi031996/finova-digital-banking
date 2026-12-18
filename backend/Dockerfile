FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -B -DskipTests package && cp target/*.jar /app.jar
FROM eclipse-temurin:21-jre-jammy
RUN groupadd -r finova && useradd -r -g finova finova
WORKDIR /app
COPY --from=build /app.jar app.jar
USER finova
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
