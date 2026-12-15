#Requires -Version 7.4
param([Parameter(Mandatory)][string]$Report)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$compose = @('compose','-f',(Join-Path $PSScriptRoot '../compose.yaml'))
function Read-Status {
    $lines = & docker @compose exec -T openbao bao status -format=json
    $code = $LASTEXITCODE
    if ($code -notin 0,2) { throw "No se pudo leer el estado: $code" }
    $status = $lines | ConvertFrom-Json
    if ($status.initialized -ne $false -or $status.sealed -ne $true -or $status.storage_type -ne 'raft') {
        throw 'Este ensayo solo admite una instancia Raft sellada anterior a la ceremonia.'
    }
    $status
}
function Volume-Info {
    $id = & docker @compose ps -q openbao
    $config = (docker inspect $id | ConvertFrom-Json)[0]
    $raft = $config.Mounts | Where-Object Destination -eq '/openbao/file'
    $inode = & docker @compose exec -T openbao stat -c %i /openbao/file/vault.db
    if ($LASTEXITCODE -ne 0 -or !$raft.Name) { throw 'No se verificó el volumen de datos Raft.' }
    @{container=$id; volume=$raft.Name; databaseInode="$inode"; user=$config.Config.User; image=$config.Config.Image}
}
function Reject-Tls([string]$Setting,[string]$Pattern) {
    $diagnostic = (& docker @compose exec -T -e $Setting openbao bao status 2>&1 | Out-String)
    $rc = $LASTEXITCODE
    if ($rc -ne 1 -or $diagnostic -notmatch $Pattern) { throw "No se confirmó rechazo esperado: $Pattern" }
    @{exitCode=$rc; observed=$Pattern}
}
$before = Read-Status
$original = Volume-Info
$untrusted = Reject-Tls 'BAO_CACERT=/etc/ssl/certs/ca-certificates.crt' 'certificate signed by unknown authority'
$wrongName = Reject-Tls 'BAO_ADDR=https://127.0.0.1:8200' 'cannot validate certificate for 127.0.0.1'
& docker @compose up -d --force-recreate --wait --wait-timeout 50 openbao
if ($LASTEXITCODE -ne 0) { throw 'Falló la recreación del contenedor.' }
$after = Read-Status
$current = Volume-Info
if ($original.container -eq $current.container -or $original.databaseInode -ne $current.databaseInode -or $original.volume -ne $current.volume) { throw 'No se confirmó persistencia del volumen Raft.' }
$swap = & docker @compose exec -T openbao cat /sys/fs/cgroup/memory.swap.max
if ($LASTEXITCODE -ne 0 -or $swap -ne '0') { throw 'No se confirmó swap deshabilitado.' }
$revision = git rev-parse HEAD
$hashes = [ordered]@{}
foreach ($file in 'compose.yaml','config/server.hcl','scripts/preflight.ps1','scripts/new-tls.ps1') {
    $hashes[$file] = (Get-FileHash (Join-Path $PSScriptRoot "../$file")).Hash
}
@{utc=[DateTime]::UtcNow.ToString('o'); command='infra/crypto-poc/scripts/preflight.ps1 -Report <archivo nuevo>';
    gitBase=$revision; configurationHashes=$hashes; version=$after.version; original=$original; recreated=$current;
    storage=$after.storage_type; initialized=$after.initialized; sealed=$after.sealed;
    cgroupSwapMax=$swap; E23=@{status='PASSED'; validCaAndDns='seal-status JSON recibido'; wrongName=$wrongName; untrustedCa=$untrusted};
    limitation='Instancia previa a ceremonia. Persistencia del fichero Raft, sin datos ni claves de Transit.'} |
    ConvertTo-Json -Depth 6 | Set-Content -LiteralPath $Report
