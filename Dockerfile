FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src src
# Offline: only the step above needs the network. CI runs the tests in a different job.
RUN mvn -o -q -DskipTests package

FROM eclipse-temurin:27-jre
RUN useradd --system --uid 10001 app && mkdir /data && chown app /data
COPY --from=build /src/target/groupselection-0.0.1-SNAPSHOT.jar /app/groupbuilder.jar
USER app
ENV PORT=8080 DATA_FILE=/data/groupbuilder.json
EXPOSE 8080
VOLUME /data
# "docker compose ps" shows "unhealthy" if the app stops answering.
HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=3 \
  CMD curl --fail --silent --output /dev/null http://localhost:${PORT}/api/event || exit 1
CMD ["java", "-jar", "/app/groupbuilder.jar"]
