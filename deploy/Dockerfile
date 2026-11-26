# The jar is built on your dev machine (it needs the sibling Android repo on disk to pull in
# the :engine module — something a plain Docker build context on EC2 does not have), then this
# image just packages that already-built jar. See deploy/README.md for the exact command.
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY vedic-web.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar", "--spring.profiles.active=aws"]
