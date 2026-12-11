#Requires -Version 5.1
[CmdletBinding()]
param(
    [string]$ContainerName = 'poc-oracle19c',
    [string]$DockerContext = 'desktop-linux',
    [string]$ServiceName = 'UNIJUDPDB'
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $PSScriptRoot 'secrets-layout.ps1')
$layout = Initialize-UnijudSecretLayout -ProjectRoot $projectRoot

function New-RandomBytes([int]$length) {
    $bytes = New-Object byte[] $length
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    return $bytes
}

function New-JudicialPassword() {
    return -join ((New-RandomBytes 10) | ForEach-Object { '{0:x2}' -f $_ })
}

function Invoke-OracleSql([string]$sysPassword, [string]$sqlBody) {
    $connect = "sys/$sysPassword@localhost:1521/$ServiceName as sysdba"
    $sqlDir = Join-Path $projectRoot '.poc/sql'
    [void][System.IO.Directory]::CreateDirectory($sqlDir)
    $tempSql = Join-Path $sqlDir '_rotate_judicial.sql'
    $utf8 = New-Object System.Text.UTF8Encoding $false
    [System.IO.File]::WriteAllText($tempSql, $sqlBody, $utf8)
    Get-Content -LiteralPath $tempSql -Raw | docker --context $DockerContext exec -i $ContainerName sqlplus -s $connect
}

function Test-OracleLogin([string]$user, [string]$password, [switch]$Sysdba) {
    $connect = "$user/$password@localhost:1521/$ServiceName"
    if ($Sysdba) { $connect += ' as sysdba' }
    $sql = @'
SET FEEDBACK OFF HEADING OFF PAGESIZE 0
WHENEVER SQLERROR EXIT SQL.SQLCODE
SELECT 'OK' FROM dual;
EXIT;
'@
    $out = ($sql | docker --context $DockerContext exec -i $ContainerName sqlplus -s $connect 2>&1) -join ' '
    return $out -match '\bOK\b'
}

if (-not (docker --context $DockerContext ps -q -f "name=^/${ContainerName}$")) {
    throw "El contenedor $ContainerName no está en ejecución."
}

$sysPath = Get-UnijudSecretPath -Name 'ORACLE_PASSWORD' -Layout $layout
$judicialPath = Get-UnijudSecretPath -Name 'ORACLE_JUDICIAL_PASSWORD' -Layout $layout
$currentSys = [System.IO.File]::ReadAllText($sysPath).TrimEnd("`r", "`n")
if (-not (Test-OracleLogin 'sys' $currentSys -Sysdba)) {
    throw 'ORACLE_PASSWORD no autentica como SYS. Corrige la clave en bd/ antes de rotar UNIJUD_APP.'
}

$newJudicial = New-JudicialPassword
$sql = @"
WHENEVER SQLERROR EXIT SQL.SQLCODE
ALTER SESSION SET CONTAINER=$ServiceName;
ALTER USER unijud_app IDENTIFIED BY "$newJudicial";
EXIT;
"@
Invoke-OracleSql $currentSys $sql

if (-not (Test-OracleLogin 'unijud_app' $newJudicial)) {
    throw 'La nueva clave de UNIJUD_APP no autenticó tras ALTER USER.'
}
Write-Host 'Verificado login: unijud_app'

$staging = "$judicialPath.new"
[System.IO.File]::WriteAllText($staging, $newJudicial)
Move-Item -LiteralPath $staging -Destination $judicialPath -Force
Write-Host "Rotada ORACLE_JUDICIAL_PASSWORD en $judicialPath"
Write-Host 'Actualiza SPRING_DATASOURCE_PASSWORD / Compose si la app ya estaba en ejecución y reinicia app.'