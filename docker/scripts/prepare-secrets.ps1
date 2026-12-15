#Requires -Version 7.4
[CmdletBinding()]
param([string]$DockerContext = 'desktop-linux')

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $PSScriptRoot 'secrets-layout.ps1')
. (Join-Path $projectRoot 'scripts/totp-code.ps1')
$layout = Initialize-UnijudSecretLayout -ProjectRoot $projectRoot

$projectName = 'unijud-poc'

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

$oracleVolumes = @(
    docker --context $dockerContext volume ls --quiet `
        --filter "label=com.docker.compose.project=$projectName" `
        --filter 'label=com.docker.compose.volume=oracle_data'
) | Where-Object { $_ }

$required = $layout.DbNames + $layout.SistemaNames + $layout.CryptoNames
foreach ($name in $required) {
    $path = Get-UnijudSecretPath -Name $name -Layout $layout
    if (Test-Path -LiteralPath $path -PathType Leaf) { continue }
    if ($oracleVolumes -and ($layout.DbNames -contains $name -or $name -eq 'POC_KEK_V1')) {
        throw "Falta $name en .poc/docker-secrets/bd o crypto y ya existe el volumen Oracle. Recupera la copia original."
    }
    [System.IO.File]::WriteAllText($path, (New-SyntheticSecretValue $name))
    $folder = if ($layout.DbNames -contains $name) { 'bd' } elseif ($layout.SistemaNames -contains $name) { 'sistema' } else { 'crypto' }
    Write-Host "Se generó $name en docker-secrets/$folder."
}


Get-UnijudSecretPath -Name 'ORACLE_PASSWORD' -Layout $layout
