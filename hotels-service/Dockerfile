FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 --user-group appuser \
    && mkdir -p /app/logs \
    && chown -R appuser:appuser /app/logs
COPY --chown=appuser:appuser target/com-hotelsbook-services-0.0.1-SNAPSHOT.jar app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "app.jar"]

