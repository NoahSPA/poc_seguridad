#Requires -Version 5.1
[CmdletBinding()]
param([switch]$GenerateMissing)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $PSScriptRoot 'secrets-layout.ps1')
. (Join-Path $projectRoot 'scripts/totp-code.ps1')
$layout = Initialize-UnijudSecretLayout -ProjectRoot $projectRoot

$appSecrets = $layout.SistemaNames | ForEach-Object {
    @{ Name = $_; Kind = 'sistema'; Detail = switch ($_) {
            'POC_LOGIN_PASSWORD' { 'consulta-demo' }
            'POC_RESERVED_CIVIL_PASSWORD' { 'lector-civil' }
            'POC_RESERVED_LABOR_PASSWORD' { 'lector-laboral' }
            'POC_AUDITOR_PASSWORD' { 'auditor-demo' }
            'POC_ADMIN_PASSWORD' { 'admin-demo' }
            'POC_SOPORTE_PASSWORD' { 'soporte-demo' }
            'POC_SEGURIDAD_PASSWORD' { 'seguridad-demo' }
            'POC_TRIBUNAL_PASSWORD' { 'tribunal-demo' }
            'POC_INGRESADOR_PASSWORD' { 'ingresador-demo' }
            'POC_TRAMITADOR_PASSWORD' { 'tramitador-demo' }
            'POC_LOGIN_TOTP_SECRET' { 'TOTP consulta-demo' }
            'POC_RESERVED_CIVIL_TOTP_SECRET' { 'TOTP lector-civil' }
            'POC_RESERVED_LABOR_TOTP_SECRET' { 'TOTP lector-laboral' }
            'POC_AUDITOR_TOTP_SECRET' { 'TOTP auditor-demo' }
            'POC_ADMIN_TOTP_SECRET' { 'TOTP admin-demo' }
            'POC_SOPORTE_TOTP_SECRET' { 'TOTP soporte-demo' }
            'POC_SEGURIDAD_TOTP_SECRET' { 'TOTP seguridad-demo' }
            'POC_TRIBUNAL_TOTP_SECRET' { 'TOTP tribunal-demo' }
            'POC_INGRESADOR_TOTP_SECRET' { 'TOTP ingresador-demo' }
            'POC_TRAMITADOR_TOTP_SECRET' { 'TOTP tramitador-demo' }
        } }
}
$dbSecrets = $layout.DbNames | ForEach-Object {
    @{ Name = $_; Kind = 'bd'; Detail = switch ($_) {
            'ORACLE_PASSWORD' { 'SYS / contenedor' }
            'ORACLE_JUDICIAL_PASSWORD' { 'UNIJUD_APP' }
            'POC_AUDIT_DB_OWNER_PASSWORD' { 'AUDIT_OWNER' }
            'POC_AUDIT_DB_WRITER_PASSWORD' { 'AUDIT_WRITER' }
            'POC_AUDIT_DB_READER_PASSWORD' { 'AUDIT_READER' }
        } }
}
$cryptoSecrets = @(@{ Name = 'POC_KEK_V1'; Kind = 'crypto'; Detail = 'KEK V1 Base64' })
$all = $appSecrets + $dbSecrets + $cryptoSecrets

function New-SyntheticSecretValue([string]$name) {
    if ($name -like '*_TOTP_SECRET') {
        $bytes = New-Object byte[] 20
        [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
        return ConvertTo-UnijudBase32 -Bytes $bytes
    }
    if ($name -eq 'POC_KEK_V1') {
        $bytes = New-Object byte[] 32
        [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
        return [Convert]::ToBase64String($bytes)
    }
    if ($name -eq 'ORACLE_PASSWORD') {
        $bytes = New-Object byte[] 24
        [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
        return -join ($bytes | ForEach-Object { '{0:x2}' -f $_ })
    }
    $bytes = New-Object byte[] 32
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    return -join ($bytes | ForEach-Object { '{0:x2}' -f $_ })
}

$dockerContext = 'desktop-linux'
$projectName = 'unijud-poc'
$oracleVolumes = @(
    docker --context $dockerContext volume ls --quiet `
        --filter "label=com.docker.compose.project=$projectName" `
        --filter 'label=com.docker.compose.volume=oracle_data'
) | Where-Object { $_ }

if ($GenerateMissing) {
    if ($oracleVolumes) {
        throw 'Hay volumen Oracle de Compose. No generes claves nuevas; recupera .poc/docker-secrets/bd.'
    }
    foreach ($entry in $all) {
        $path = Get-UnijudSecretPath -Name $entry.Name -Layout $layout
        if (-not (Test-Path -LiteralPath $path -PathType Leaf)) {
            [System.IO.File]::WriteAllText($path, (New-SyntheticSecretValue $entry.Name))
            Write-Host "Generado $($entry.Name) en $($entry.Kind)"
        }
    }
}

Write-Host ''
Write-Host 'Carpeta: .poc/docker-secrets/{bd|sistema|crypto}'
Write-Host 'Archivo                          Tipo      Estado     Referencia'
Write-Host '-------------------------------  --------  ---------  ------------------'
foreach ($entry in $all) {
    $path = Get-UnijudSecretPath -Name $entry.Name -Layout $layout
    $state = if (Test-Path -LiteralPath $path -PathType Leaf) { 'presente' } else { 'FALTA' }
    Write-Host ('{0,-32} {1,-9} {2,-9} {3}' -f $entry.Name, $entry.Kind, $state, $entry.Detail)
}
Write-Host ''
if ($oracleVolumes) {
    Write-Host 'Volumen unijud-poc_oracle_data: existe (no regeneres claves de BD).'
} else {
    Write-Host 'Volumen unijud-poc_oracle_data: no detectado (puedes -GenerateMissing si faltan archivos).'
}