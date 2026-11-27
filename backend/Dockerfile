FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace/backend
COPY backend/.mvn/ .mvn/
COPY backend/mvnw backend/pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -ntp dependency:go-offline
COPY backend/src/ src/
COPY docs/ /workspace/docs/
RUN ./mvnw -B -ntp verify

FROM eclipse-temurin:21-jre-alpine AS runtime
RUN apk add --no-cache curl && addgroup -S finora && adduser -S finora -G finora
WORKDIR /app
COPY --from=build --chown=finora:finora /workspace/backend/target/finora.jar app.jar
USER finora
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
