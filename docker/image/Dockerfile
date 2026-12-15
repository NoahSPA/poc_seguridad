# syntax=docker/dockerfile:1@sha256:572cebbc2b15e6f84c077742952674889cb63cd5e9b80abdffcbe587b6f19183
FROM node:24.24.0-bookworm-slim@sha256:115c0283a4266dd3efe6c0cd3841738842d8fd66fb8b4fd2eebbaee2ff7d27b8 AS frontend
WORKDIR /build/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --ignore-scripts --no-audit --no-fund
COPY frontend/angular.json frontend/tsconfig.json ./
COPY frontend/src/ src/
RUN npm run build

FROM eclipse-temurin:25.0.5.1_2-jdk-noble@sha256:acc4d8b32758e9f7d0b00de5ac67a44d84681a4e771f2e7b4519f6d35446614d AS maven-toolchain
ADD https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.10.3/apache-maven-3.10.3-bin.tar.gz /tmp/maven.tar.gz
RUN echo '7d3df2acfb4fd2a6e0e2bd19509e336484cc7c205e6c26bdba4cf5656a6513ee64d97e8de0350eb484b8e905c9b4b0058b9a14086293fed788599b593a3c16ff  /tmp/maven.tar.gz' | sha512sum -c - \
    && mkdir -p /usr/share/maven \
    && tar -xzf /tmp/maven.tar.gz -C /usr/share/maven --strip-components=1 \
    && rm /tmp/maven.tar.gz
ENV MAVEN_HOME=/usr/share/maven
ENV PATH=/usr/share/maven/bin:$PATH

FROM maven-toolchain AS backend
WORKDIR /build/backend
COPY backend/pom.xml ./
COPY backend/src/ src/
COPY --from=frontend /build/frontend/dist/ /build/frontend/dist/
# SEC-026 inspecciona la plantilla Angular y su componente durante Maven verify.
COPY --from=frontend /build/frontend/src/app/ /build/frontend/src/app/
ARG G5_MAVEN_TRACE=0
RUN --mount=type=cache,target=/root/.m2/repository,sharing=locked \
    if [ "$G5_MAVEN_TRACE" = 1 ]; then set -- -X; else set --; fi \
    && mvn -B -ntp "$@" clean verify

FROM eclipse-temurin:25.0.5.1_2-jre-noble@sha256:5136db48248b6159e43f6f1ce535fa5d06eb8848f1afbb13d31f4ac1c7f8cc66
# USN-9730-1: fijar la misma versión corregida en los paquetes de glibc presentes.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
       libc6=2.39-0ubuntu8.13 libc-bin=2.39-0ubuntu8.13 locales=2.39-0ubuntu8.13 \
    && for package in libc6 libc-bin locales; do \
         test "$(dpkg-query -W -f='${Version}' "$package")" = '2.39-0ubuntu8.13' || exit 1; \
       done \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --gid 10001 unijud \
    && useradd --uid 10001 --gid 10001 --no-create-home unijud \
    && install -d -m 0700 -o unijud -g unijud /var/lib/unijud/audit
WORKDIR /app
COPY --from=backend /build/backend/target/unijud-poc-0.1.0-SNAPSHOT.jar app.jar
COPY docker/image/entrypoint.sh /app/entrypoint.sh
USER 10001:10001
ENTRYPOINT ["/bin/sh", "/app/entrypoint.sh"]
