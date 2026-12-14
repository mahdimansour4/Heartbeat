# syntax=docker/dockerfile:1

FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
# Tests run in CI; they need Docker themselves
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp -q -DskipTests package \
    && cp target/heartbeat-*.jar heartbeat.jar \
    && java -Djarmode=tools -jar heartbeat.jar extract --layers --destination extracted

FROM eclipse-temurin:25-jre
WORKDIR /app
# Dependencies change rarely, so they get their own layer and most rebuilds only replace the last one
COPY --from=build /build/extracted/dependencies/ ./
COPY --from=build /build/extracted/spring-boot-loader/ ./
COPY --from=build /build/extracted/snapshot-dependencies/ ./
COPY --from=build /build/extracted/application/ ./
USER 10001
EXPOSE 8080 8081
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "heartbeat.jar"]
