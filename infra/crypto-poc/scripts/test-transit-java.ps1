$ErrorActionPreference = 'Stop'

# Requiere las clases Java 25 de prueba y el caché del backend ya compilado.
$root = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$baoImage = 'quay.io/openbao/openbao@sha256:ba4b133eb9586630024e71a617e66f37f29cc3534cdd46a6233e098ceded8dc9'
$javaImage = 'sha256:26b85da2e35c3360ecc28edd6ed107cd2774a3ef4e89678c28f70265565befc1'
$serverName = 'unijud-transit-java-test-' + [Guid]::NewGuid().ToString('N')
$server = 'umask 077; mkdir "$HOME"; exec bao server -dev-tls -dev-tls-cert-dir="$HOME" >/dev/null 2>&1'
$setup = @'
set -eu
set -o pipefail
for attempt in 1 2 3 4 5 6 7 8 9 10; do
    if bao status >/dev/null 2>&1; then break; fi
    sleep 1
done
bao secrets enable transit >/dev/null
bao write transit/keys/unijud-reservados type=aes256-gcm96 >/dev/null
bao write -f transit/keys/unijud-reservados/rotate >/dev/null
bao policy write test-app - >/dev/null <<'HCL'
path "transit/datakey/plaintext/unijud-reservados" { capabilities = ["update"] }
path "transit/decrypt/unijud-reservados" { capabilities = ["update"] }
path "transit/keys/unijud-reservados" { capabilities = ["read"] }
HCL
bao policy write test-rewrap - >/dev/null <<'HCL'
path "transit/rewrap/unijud-reservados" { capabilities = ["update"] }
HCL
base64 < "$BAO_CACERT" | tr -d '\n'
printf '\n'
bao token create -orphan -no-default-policy -policy=test-app -ttl=2m -field=token
printf '\n'
bao token create -orphan -no-default-policy -policy=test-rewrap -ttl=2m -field=token
printf '\n'
'@
$client = @'
set -eu
umask 077
read -r ca
printf '%s' "$ca" | tr -d '\r' | base64 -d > /tmp/ca.pem
read -r app
printf '%s' "$app" | tr -d '\r' > /tmp/app-token
read -r maintenance
printf '%s' "$maintenance" | tr -d '\r' > /tmp/maintenance-token
unset ca app maintenance
exec java -cp '/classes:/tests:/jars/*' cl.unijud.poc.shareds.cryptography.transit.OpenBaoTransitLiveProbe /tmp/ca.pem /tmp/app-token /tmp/maintenance-token
'@

$cache = Join-Path $root '.tools/cache/maven'
$jarPatterns = @(
    'tools/jackson/core/jackson-core/3.1.8/jackson-core-3.1.8.jar',
    'tools/jackson/core/jackson-databind/3.1.8/jackson-databind-3.1.8.jar',
    'com/fasterxml/jackson/core/jackson-annotations/2.21/jackson-annotations-2.21.jar'
)
$mounts = @(
    '--mount', "type=bind,source=$(Join-Path $root 'backend/target/classes'),target=/classes,readonly",
    '--mount', "type=bind,source=$(Join-Path $root 'backend/target/test-classes'),target=/tests,readonly"
)
foreach ($jar in $jarPatterns) {
    $source = (Resolve-Path (Join-Path $cache $jar)).Path
    $filename = Split-Path -Leaf $source
    $mounts += @('--mount', "type=bind,source=$source,target=/jars/$filename,readonly")
}

$serverId = docker run -d --rm --name $serverName --read-only --pull=never --network none `
    --tmpfs /tmp:rw,noexec,nosuid,nodev -e HOME=/tmp/test-bao -e BAO_ADDR=https://localhost:8200 `
    -e BAO_CACERT=/tmp/test-bao/vault-ca.pem --entrypoint /bin/sh $baoImage -c $server
if ($LASTEXITCODE -ne 0 -or !$serverId) { throw 'No se inició el OpenBao desechable.' }
try {
    # Credenciales sintéticas via stdin a tmpfs, fuera del entorno y de los argumentos del cliente.
    $inputLines = @($setup | docker exec -i $serverName /bin/sh -s | Where-Object { $_.Trim().Length -gt 0 })
    if ($LASTEXITCODE -ne 0 -or $inputLines.Count -ne 3) {
        throw "Falló el aprovisionamiento aislado del contrato Java (código $LASTEXITCODE, $($inputLines.Count) campos)."
    }
    $inputLines | docker run -i --rm --read-only --pull=never --network "container:$serverName" `
        --tmpfs /tmp:rw,noexec,nosuid,nodev @mounts --entrypoint /bin/sh $javaImage -c $client
    if ($LASTEXITCODE -ne 0) { throw "El recorrido Java terminó con código $LASTEXITCODE." }
} finally {
    Remove-Variable -Name inputLines -ErrorAction SilentlyContinue
    docker stop $serverName | Out-Null
}
