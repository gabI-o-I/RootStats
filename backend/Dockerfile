FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S -g 10001 rootstats && adduser -S -D -H -u 10001 -G rootstats rootstats
WORKDIR /app
COPY target/root-chronicles-*.jar app.jar
USER rootstats
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
