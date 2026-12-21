#!/bin/sh
set -eu
umask 077

load_secrets() {
    for name in "$@"; do
        value=$(cat "/run/secrets/$name")
        if [ -z "$value" ]; then
            printf 'Falta el secreto %s\n' "$name" >&2
            exit 1
        fi
        export "$name=$value"
    done
}

load_secrets POC_LOGIN_PASSWORD POC_RESERVED_CIVIL_PASSWORD POC_RESERVED_LABOR_PASSWORD \
    POC_AUDITOR_PASSWORD POC_ADMIN_PASSWORD POC_SOPORTE_PASSWORD \
    POC_SEGURIDAD_PASSWORD POC_TRIBUNAL_PASSWORD POC_INGRESADOR_PASSWORD POC_TRAMITADOR_PASSWORD \
    POC_MULTI_TRIBUNAL_PASSWORD \
    POC_LOGIN_TOTP_SECRET POC_RESERVED_CIVIL_TOTP_SECRET POC_RESERVED_LABOR_TOTP_SECRET \
    POC_AUDITOR_TOTP_SECRET POC_ADMIN_TOTP_SECRET POC_SOPORTE_TOTP_SECRET \
    POC_SEGURIDAD_TOTP_SECRET POC_TRIBUNAL_TOTP_SECRET POC_INGRESADOR_TOTP_SECRET POC_TRAMITADOR_TOTP_SECRET \
    POC_MULTI_TRIBUNAL_TOTP_SECRET \
    ORACLE_JUDICIAL_PASSWORD POC_KEK_V1

export SPRING_DATASOURCE_PASSWORD="$ORACLE_JUDICIAL_PASSWORD"

tls_dir=/tmp/unijud-tls
mkdir "$tls_dir"
export POC_TLS_KEYSTORE="file:$tls_dir/localhost.p12"
POC_TLS_PASSWORD=$(head -c 32 /dev/urandom | base64)
export POC_TLS_PASSWORD

if [ "${POC_CRYPTO_EPHEMERAL_KEK:-false}" = true ]; then
    POC_KEK_V1=$(head -c 32 /dev/urandom | base64)
    export POC_KEK_V1
else
    export POC_KEK_V1
fi

keytool -genkeypair -alias localhost -dname 'CN=localhost' -ext 'SAN=dns:localhost,ip:127.0.0.1' \
    -keyalg RSA -keysize 2048 -validity 1 -storetype PKCS12 -keystore "$tls_dir/localhost.p12" \
    -storepass:env POC_TLS_PASSWORD
keytool -exportcert -rfc -alias localhost -keystore "$tls_dir/localhost.p12" \
    -storepass:env POC_TLS_PASSWORD -file "$tls_dir/localhost.pem"

exec java -jar /app/app.jar "$@"
