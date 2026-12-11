#Requires -Version 5.1
[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $PSScriptRoot 'secrets-layout.ps1')
$layout = Initialize-UnijudSecretLayout -ProjectRoot $projectRoot
$secretPath = Get-UnijudSecretPath -Name 'ORACLE_PASSWORD' -Layout $layout
$composeFile = Join-Path (Split-Path -Parent $PSScriptRoot) 'compose/oracle.yaml'
$projectName = 'unijud-oracle'
$dockerContext = 'desktop-linux'

if (-not $env:ORACLE_19C_IMAGE) {
    throw 'Define ORACLE_19C_IMAGE con la imagen Oracle 19c ya autorizada en el registro de Oracle.'
}

$oracleVolumes = docker --context $dockerContext volume ls --quiet `
    --filter "label=com.docker.compose.project=$projectName" `
    --filter 'label=com.docker.compose.volume=oracle_data'

if (-not (Test-Path -LiteralPath $secretPath -PathType Leaf)) {
    if ($oracleVolumes) {
        throw 'Ya existe el volumen de Oracle. Recupera ORACLE_PASSWORD en .poc/docker-secrets/bd.'
    }
    $bytes = New-Object byte[] 24
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $password = -join ($bytes | ForEach-Object { '{0:x2}' -f $_ })
    [System.IO.File]::WriteAllText($secretPath, $password)
}

$password = [System.IO.File]::ReadAllText($secretPath).TrimEnd("`r", "`n")
if ([string]::IsNullOrWhiteSpace($password)) {
    throw 'ORACLE_PASSWORD debe ser una sola línea no vacía.'
}

try {
    $env:ORACLE_PASSWORD = $password
    docker --context $dockerContext compose --project-name $projectName -f $composeFile up -d
} finally {
    Remove-Item Env:ORACLE_PASSWORD -ErrorAction SilentlyContinue
}