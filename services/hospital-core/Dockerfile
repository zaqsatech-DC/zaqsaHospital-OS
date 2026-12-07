# Multi-stage build for ZAQSA Hospital OS unified backend (Java 21)
FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /build

COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S zaqsa && adduser -S -u 1001 -G zaqsa zaqsa \
    && apk add --no-cache wget

COPY --from=build /build/target/hospital-core-*.jar app.jar
RUN chown zaqsa:zaqsa /app/app.jar

USER zaqsa

ENV PORT=8080 \
    JAVA_OPTS="-XX:+UseSerialGC -XX:MaxRAMPercentage=75.0 -XX:MaxMetaspaceSize=256m -Xss256k -Duser.timezone=Asia/Kolkata"

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
    CMD wget -qO- http://127.0.0.1:8080/health >/dev/null 2>&1 || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
