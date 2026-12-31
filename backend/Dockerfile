FROM eclipse-temurin:17-jdk-jammy AS build

WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw

COPY src/ src/
RUN ./mvnw -B package -DskipTests

FROM eclipse-temurin:17-jre-jammy

WORKDIR /app

RUN mkdir -p /app/uploads \
    && groupadd --system --gid 10001 appuser \
    && useradd --system --uid 10001 --gid appuser --create-home appuser \
    && chown appuser:appuser /app /app/uploads

COPY --from=build --chown=appuser:appuser \
    /workspace/target/backend-0.0.1-SNAPSHOT.jar /app/app.jar

USER appuser

EXPOSE 8081
ENV PORT=8081

ENTRYPOINT ["sh", "-c", "exec java -jar /app/app.jar --server.port=${PORT:-8081}"]
