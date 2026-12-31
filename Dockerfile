FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
# The tests need a database, so the CI workflow runs them before anything is deployed.
RUN mvn -B -q package -DskipTests && mkdir app && cd app && jar xf ../target/chatpal.war

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system chatpal
COPY --from=build /build/app .
USER chatpal
EXPOSE 8080
# Sized for a small server: 512 MB of memory and a fraction of a CPU.
ENTRYPOINT ["java", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Xmx192m", "-Xss512k", \
    "-XX:MaxMetaspaceSize=160m", "-XX:ReservedCodeCacheSize=48m", "-XX:+ExitOnOutOfMemoryError", \
    "org.springframework.boot.loader.launch.WarLauncher"]
