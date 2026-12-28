FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
ENV PORT=8080
RUN useradd --system --uid 10001 --create-home appuser \
    && mkdir -p /app/uploads/cvs \
    && chown -R appuser:appuser /app
COPY --from=build --chown=appuser:appuser /workspace/target/hirestack-*.jar /app/app.jar
USER appuser
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java -jar /app/app.jar --server.port=${PORT:-8080}"]
