FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
RUN mvn -B -pl ssp-fraude-processor -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache libstdc++
WORKDIR /app
COPY --from=build /workspace/ssp-fraude-processor/target/ssp-fraude-processor-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
