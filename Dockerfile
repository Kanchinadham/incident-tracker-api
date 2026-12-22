FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /src
COPY IncidentServer.java .
RUN javac -d /out IncidentServer.java

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN groupadd --gid 10001 app && useradd --uid 10001 --gid app --no-create-home app
COPY --from=build /out/ /app/
USER 10001:10001
EXPOSE 8080
CMD ["java", "-cp", "/app", "IncidentServer", "0.0.0.0", "8080"]
