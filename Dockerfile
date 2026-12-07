FROM eclipse-temurin:25-jdk@sha256:eb239215d8ac266fa3bee3a79b24274dcfb53ce7e762d24d2147685435b1aaec AS build

WORKDIR /workspace

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl ca-certificates \
    && rm -rf /var/lib/apt/lists/*

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/

RUN chmod +x mvnw
RUN ./mvnw -B package -DskipTests

FROM eclipse-temurin:27-jre-alpine-3.24@sha256:51f686a5322c0b762dff27e8e94b4b6582d7e71321d3a23b1f3c53b4078aabc5 AS runtime

WORKDIR /app

COPY --from=build /workspace/target/*.jar /app/app.jar
COPY pki/ /pki/

ENV ORGSIM_WORK_DIR=/work \
    ORGSIM_ISSUER_CERT=/pki/int2.pem \
    ORGSIM_ISSUER_KEY=/pki/int2.key \
    ORGSIM_ISSUER_CHAIN_CERT=/pki/int1.pem \
    JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8

RUN mkdir -p /work

EXPOSE 8090

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
