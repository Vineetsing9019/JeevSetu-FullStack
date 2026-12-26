# Online demo image for Render (free plan, 512 MB).
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
ENV SPRING_PROFILES_ACTIVE=demo
EXPOSE 8080
# Memory plan for 512 MB: half for the Java heap (256 MB), the rest for classes, threads and the JIT.
#   MaxRAMPercentage=50      heap = 50% of the container
#   UseSerialGC              the smallest garbage collector (there is one CPU anyway)
#   TieredStopAtLevel=1      simple JIT only: a much smaller code cache and a faster start on 0.1 CPU
#   Xss256k                  small thread stacks (with server.tomcat.threads.max=30)
#   ExitOnOutOfMemoryError   if memory ever runs out, stop, so Render starts a fresh copy (not a half-dead server)
CMD ["sh", "-c", "java -XX:MaxRAMPercentage=50 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss256k -XX:+ExitOnOutOfMemoryError -jar app.jar"]
