$ErrorActionPreference = 'Stop'

# La imagen debe estar disponible en el daemon local. El servidor y sus
# credenciales de prueba existen únicamente en un contenedor sin red ni volúmenes.
$image = 'quay.io/openbao/openbao@sha256:ba4b133eb9586630024e71a617e66f37f29cc3534cdd46a6233e098ceded8dc9'
$probe = @'
set -eu
set -o pipefail
export HOME=/tmp/bao-probe BAO_ADDR=https://localhost:8200 BAO_CACERT=/tmp/bao-probe/vault-ca.pem
mkdir -m 700 "$HOME"
bao server -dev-tls -dev-tls-cert-dir="$HOME" >/dev/null 2>&1 &
server=$!
trap 'kill "$server" 2>/dev/null || true' EXIT
for attempt in 1 2 3 4 5 6 7 8 9 10; do
    if bao status >/dev/null 2>&1; then break; fi
    sleep 1
done
bao version
bao status -format=json | grep -E '^[[:space:]]*"(initialized|sealed|version)"'
bao secrets enable transit >/dev/null
# Solo se rota una clave creada en esta instancia desechable.
alias=contract-probe
bao write "transit/keys/$alias" type=aes256-gcm96 >/dev/null
bao write -f "transit/keys/$alias/rotate" >/dev/null
bao write transit/keys/other-probe type=aes256-gcm96 >/dev/null
metadata="$(bao read -format=json "transit/keys/$alias" |
    grep -E '^[[:space:]]*"(auto_rotate_period|derived|latest_version|name)"')"
printf '%s\n' "$metadata" | grep -Eq '^[[:space:]]*"auto_rotate_period": 0,?$'
printf '%s\n' "$metadata" | grep -Eq '^[[:space:]]*"latest_version": 2,?$'
printf '%s\n' "$metadata" | grep -Eq '^[[:space:]]*"name": "contract-probe",?$'
printf '%s\n' "$metadata"

bao policy write probe-app - >/dev/null <<'HCL'
path "transit/datakey/plaintext/contract-probe" { capabilities = ["update"] }
path "transit/decrypt/contract-probe" { capabilities = ["update"] }
path "transit/keys/contract-probe" { capabilities = ["read"] }
HCL
bao policy write probe-rewrap - >/dev/null <<'HCL'
path "transit/rewrap/contract-probe" { capabilities = ["update"] }
HCL
app="$(bao token create -orphan -no-default-policy -policy=probe-app -ttl=2m -field=token)"
rewrap="$(bao token create -orphan -no-default-policy -policy=probe-rewrap -ttl=2m -field=token)"
expect_denied() {
    if denial="$("$@" 2>&1)"; then
        return 1
    fi
    printf '%s\n' "$denial" | grep -q '^Code: 403\.'
    unset denial
}

export BAO_TOKEN="$app"
path="transit/datakey/plaintext/$alias"
bao path-help -format=json "$path" 2>/dev/null | grep -q '"key_version"'
printf '%s\n' 'request.supports_key_version=true'
response="$(bao write -format=json "$path" bits=256 key_version=1)"
fields="$(printf '%s\n' "$response" | sed -nE 's/^[[:space:]]{4}"([a-z_]+)":.*/\1/p')"
version="$(printf '%s\n' "$response" | sed -nE 's/^[[:space:]]*"key_version":[[:space:]]*([0-9]+).*/\1/p')"
wrapped="$(printf '%s\n' "$response" | sed -nE 's/^[[:space:]]*"ciphertext":[[:space:]]*"([^"]+)".*/\1/p')"
dek="$(printf '%s\n' "$response" | sed -nE 's/^[[:space:]]*"plaintext":[[:space:]]*"([^"]+)".*/\1/p')"
unset response
printf 'datakey.data.fields=%s\n' "$(printf '%s\n' "$fields" | paste -sd ',' -)"
test "$version" = 1
printf '%s\n' "$wrapped" | grep -Eq '^vault:v1:[A-Za-z0-9+/]{80}$'
test "$(printf '%s' "$dek" | base64 -d | wc -c)" -eq 32
test "$(bao write -field=plaintext "transit/decrypt/$alias" ciphertext="$wrapped")" = "$dek"
printf '%s\n' 'request.explicit_version=1 latest=2 response.key_version=1 wrapper_version=1 dek_bits=256 decrypt=PASS'
expect_denied bao write -f "transit/keys/$alias/rotate"
expect_denied bao read "transit/export/encryption-key/$alias"
expect_denied bao delete "transit/keys/$alias"
expect_denied bao write "transit/keys/$alias/config" exportable=true
expect_denied bao write -f auth/token/create
expect_denied bao write transit/datakey/plaintext/other-probe bits=256
printf '%s\n' 'app.rotate=403 app.export=403 app.delete=403 app.key_config=403 app.token_create=403 app.other_alias=403'

export BAO_TOKEN="$rewrap"
next="$(bao write -field=ciphertext "transit/rewrap/$alias" ciphertext="$wrapped" key_version=2)"
printf '%s\n' "$next" | grep -Eq '^vault:v2:[A-Za-z0-9+/]{80}$'
expect_denied bao write "transit/decrypt/$alias" ciphertext="$next"
expect_denied bao write "$path" bits=256 key_version=2
export BAO_TOKEN="$app"
test "$(bao write -field=plaintext "transit/decrypt/$alias" ciphertext="$next")" = "$dek"
unset BAO_TOKEN app rewrap dek
printf '%s\n' 'rewrap.wrapper_version=2 dek_unchanged=PASS rewrap.decrypt=DENIED rewrap.datakey=DENIED'
'@

$probe | docker run --rm -i --pull=never --network none --read-only `
    --tmpfs /tmp:rw,noexec,nosuid,nodev --entrypoint /bin/sh $image -s
if ($LASTEXITCODE -ne 0) {
    throw "La prueba aislada de contrato Transit terminó con código $LASTEXITCODE."
}
