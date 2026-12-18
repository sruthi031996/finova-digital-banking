FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY backend/pom.xml .
COPY backend/src src
RUN mvn -B -DskipTests package && cp target/*.jar /app.jar
FROM eclipse-temurin:21-jre-jammy
RUN groupadd -r finova && useradd -r -g finova finova
WORKDIR /app
COPY --from=build /app.jar app.jar
COPY deployment/aws/rds-ca.pem /app/rds-ca.pem
USER finova
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
