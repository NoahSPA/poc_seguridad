# syntax=docker/dockerfile:1@sha256:572cebbc2b15e6f84c077742952674889cb63cd5e9b80abdffcbe587b6f19183
FROM node:24.24.0-bookworm-slim@sha256:115c0283a4266dd3efe6c0cd3841738842d8fd66fb8b4fd2eebbaee2ff7d27b8 AS frontend
WORKDIR /build/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --ignore-scripts --no-audit --no-fund
COPY frontend/angular.json frontend/tsconfig.json ./
COPY frontend/src/ src/
COPY frontend/scripts/ scripts/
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
# El contrato aprobado es parte del contexto reproducible de las pruebas, no de la imagen final.
COPY docs/api/endpoints.approved.json /build/docs/api/endpoints.approved.json
# Los artefactos de contrato extraídos se incluyen en la imagen final para que
# el runtime exponga el corte exacto que fue empaquetado.
COPY evidence/api-security/ /build/evidence/api-security/
ARG G5_MAVEN_TRACE=0
ARG RUN_ORACLE_TESTS=0
ARG POC_TEST_ORACLE_HOST=127.0.0.1
ENV POC_TEST_ORACLE_HOST=$POC_TEST_ORACLE_HOST
RUN --mount=type=cache,target=/root/.m2/repository,sharing=locked \
    --mount=type=secret,id=poc_kek,target=/build/.poc/docker-secrets/crypto/POC_KEK_V1,required=false \
    --mount=type=secret,id=multi_password,target=/build/.poc/docker-secrets/sistema/POC_MULTI_TRIBUNAL_PASSWORD,required=false \
    --mount=type=secret,id=multi_totp,target=/build/.poc/docker-secrets/sistema/POC_MULTI_TRIBUNAL_TOTP_SECRET,required=false \
    --mount=type=secret,id=oracle_judicial,target=/build/.poc/docker-secrets/bd/ORACLE_JUDICIAL_PASSWORD,required=false \
    --mount=type=secret,id=audit_writer,target=/build/.poc/docker-secrets/bd/POC_AUDIT_DB_WRITER_PASSWORD,required=false \
    --mount=type=secret,id=audit_reader,target=/build/.poc/docker-secrets/bd/POC_AUDIT_DB_READER_PASSWORD,required=false \
    --mount=type=secret,id=login_password,target=/build/.poc/docker-secrets/sistema/POC_LOGIN_PASSWORD,required=false \
    --mount=type=secret,id=login_totp,target=/build/.poc/docker-secrets/sistema/POC_LOGIN_TOTP_SECRET,required=false \
    --mount=type=secret,id=civil_password,target=/build/.poc/docker-secrets/sistema/POC_RESERVED_CIVIL_PASSWORD,required=false \
    --mount=type=secret,id=civil_totp,target=/build/.poc/docker-secrets/sistema/POC_RESERVED_CIVIL_TOTP_SECRET,required=false \
    --mount=type=secret,id=labor_password,target=/build/.poc/docker-secrets/sistema/POC_RESERVED_LABOR_PASSWORD,required=false \
    --mount=type=secret,id=labor_totp,target=/build/.poc/docker-secrets/sistema/POC_RESERVED_LABOR_TOTP_SECRET,required=false \
    --mount=type=secret,id=auditor_password,target=/build/.poc/docker-secrets/sistema/POC_AUDITOR_PASSWORD,required=false \
    --mount=type=secret,id=auditor_totp,target=/build/.poc/docker-secrets/sistema/POC_AUDITOR_TOTP_SECRET,required=false \
    --mount=type=secret,id=admin_password,target=/build/.poc/docker-secrets/sistema/POC_ADMIN_PASSWORD,required=false \
    --mount=type=secret,id=admin_totp,target=/build/.poc/docker-secrets/sistema/POC_ADMIN_TOTP_SECRET,required=false \
    --mount=type=secret,id=support_password,target=/build/.poc/docker-secrets/sistema/POC_SOPORTE_PASSWORD,required=false \
    --mount=type=secret,id=support_totp,target=/build/.poc/docker-secrets/sistema/POC_SOPORTE_TOTP_SECRET,required=false \
    --mount=type=secret,id=security_password,target=/build/.poc/docker-secrets/sistema/POC_SEGURIDAD_PASSWORD,required=false \
    --mount=type=secret,id=security_totp,target=/build/.poc/docker-secrets/sistema/POC_SEGURIDAD_TOTP_SECRET,required=false \
    --mount=type=secret,id=tribunal_password,target=/build/.poc/docker-secrets/sistema/POC_TRIBUNAL_PASSWORD,required=false \
    --mount=type=secret,id=tribunal_totp,target=/build/.poc/docker-secrets/sistema/POC_TRIBUNAL_TOTP_SECRET,required=false \
    --mount=type=secret,id=ingresador_password,target=/build/.poc/docker-secrets/sistema/POC_INGRESADOR_PASSWORD,required=false \
    --mount=type=secret,id=ingresador_totp,target=/build/.poc/docker-secrets/sistema/POC_INGRESADOR_TOTP_SECRET,required=false \
    --mount=type=secret,id=tramitador_password,target=/build/.poc/docker-secrets/sistema/POC_TRAMITADOR_PASSWORD,required=false \
    --mount=type=secret,id=tramitador_totp,target=/build/.poc/docker-secrets/sistema/POC_TRAMITADOR_TOTP_SECRET,required=false \
    export POC_MULTI_TRIBUNAL_PASSWORD="$(cat /build/.poc/docker-secrets/sistema/POC_MULTI_TRIBUNAL_PASSWORD 2>/dev/null || true)" \
    && export POC_MULTI_TRIBUNAL_TOTP_SECRET="$(cat /build/.poc/docker-secrets/sistema/POC_MULTI_TRIBUNAL_TOTP_SECRET 2>/dev/null || true)" \
    && if [ "$G5_MAVEN_TRACE" = 1 ]; then set -- -X; else set --; fi \
    && if [ "$RUN_ORACLE_TESTS" = 1 ]; then mvn -B -ntp "$@" clean verify; else mvn -B -ntp "$@" -DskipTests clean package; fi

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
COPY --from=backend /build/evidence/api-security/ /app/contract/
COPY docker/image/entrypoint.sh /app/entrypoint.sh
USER 10001:10001
ENTRYPOINT ["/bin/sh", "/app/entrypoint.sh"]
