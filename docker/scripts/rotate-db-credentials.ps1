#Requires -Version 5.1
[CmdletBinding()]
param(
    [string]$ContainerName = 'poc-oracle19c',
    [string]$DockerContext = 'desktop-linux',
    [string]$ServiceName = 'UNIJUDPDB',
    [string]$JdbcHost = '127.0.0.1:11521'
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $PSScriptRoot 'secrets-layout.ps1')
$layout = Initialize-UnijudSecretLayout -ProjectRoot $projectRoot
$reportDir = Join-Path $projectRoot '.poc/reports'
[void][System.IO.Directory]::CreateDirectory($reportDir)
$reportPath = Join-Path $reportDir 'BD-PERFILES-VERIFICADOS.md'
$jar = Join-Path $projectRoot 'backend/target/unijud-poc-0.1.0-SNAPSHOT.jar'

function New-RandomBytes([int]$length) {
    $bytes = New-Object byte[] $length
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    return $bytes
}

function New-DbSecret([string]$name) {
    if ($name -eq 'POC_KEK_V1') {
        return [Convert]::ToBase64String((New-RandomBytes 32))
    }
  # Oracle 19c admite claves largas, pero la PoC usa 20 caracteres hex (requisito mínimo auditoría).
    return -join ((New-RandomBytes 10) | ForEach-Object { '{0:x2}' -f $_ })
}

function Invoke-OracleSql([string]$sysPassword, [string]$sqlBody) {
    $connect = "sys/$sysPassword@localhost:1521/$ServiceName as sysdba"
    $sqlDir = Join-Path $projectRoot '.poc/sql'
    [void][System.IO.Directory]::CreateDirectory($sqlDir)
    $tempSql = Join-Path $sqlDir '_rotate_exec.sql'
    $utf8 = New-Object System.Text.UTF8Encoding $false
    [System.IO.File]::WriteAllText($tempSql, $sqlBody, $utf8)
    [System.IO.File]::ReadAllBytes($tempSql) | docker --context $DockerContext exec -i $ContainerName sqlplus -s $connect
}

function Test-OracleLogin([string]$user, [string]$password, [switch]$Sysdba) {
    $connect = "$user/$password@localhost:1521/$ServiceName"
    if ($Sysdba) {
        $connect += ' as sysdba'
    }
    $sql = @"
SET FEEDBACK OFF HEADING OFF PAGESIZE 0
WHENEVER SQLERROR EXIT SQL.SQLCODE
SELECT 'OK' FROM dual;
EXIT;
"@
    $out = ($sql | docker --context $DockerContext exec -i $ContainerName sqlplus -s $connect 2>&1) -join "`n"
    return $out -match 'OK'
}

function Write-SecretFile([string]$name, [string]$value) {
    if (-not (Test-UnijudSecretCategory -Name $name -ExpectedCategory 'bd' -Layout $layout)) {
        throw "El secreto $name no pertenece a la categoría bd."
    }
    $path = Get-UnijudSecretPath -Name $name -Layout $layout
    $staging = "$path.new"
    [System.IO.File]::WriteAllText($staging, $value)
    Move-Item -LiteralPath $staging -Destination $path -Force
}

$running = docker --context $DockerContext ps -q -f "name=^/${ContainerName}$"
if (-not $running) {
    throw "El contenedor $ContainerName no está en ejecución (contexto $DockerContext)."
}

$sysPath = Get-UnijudSecretPath -Name 'ORACLE_PASSWORD' -Layout $layout
if (-not (Test-Path -LiteralPath $sysPath -PathType Leaf)) {
    throw 'Falta ORACLE_PASSWORD para verificar el estado actual.'
}
$currentSys = [System.IO.File]::ReadAllText($sysPath).TrimEnd("`r", "`n")
if (-not (Test-OracleLogin 'sys' $currentSys -Sysdba)) {
    throw 'ORACLE_PASSWORD actual no autentica contra SYS. Recupera la clave correcta antes de rotar.'
}
Write-Host 'Verificado: ORACLE_PASSWORD actual (SYS).'

$dbSecretNames = @(
    'ORACLE_JUDICIAL_PASSWORD'
    'POC_AUDIT_DB_OWNER_PASSWORD'
    'POC_AUDIT_DB_WRITER_PASSWORD'
    'POC_AUDIT_DB_READER_PASSWORD'
)
$newValues = @{ ORACLE_PASSWORD = $currentSys }
foreach ($name in $dbSecretNames) {
    $newValues[$name] = New-DbSecret $name
}

$judicial = $newValues['ORACLE_JUDICIAL_PASSWORD']
$owner = $newValues['POC_AUDIT_DB_OWNER_PASSWORD']
$writer = $newValues['POC_AUDIT_DB_WRITER_PASSWORD']
$reader = $newValues['POC_AUDIT_DB_READER_PASSWORD']

$provisionSql = @"
WHENEVER SQLERROR EXIT SQL.SQLCODE
ALTER SESSION SET CONTAINER=$ServiceName;

BEGIN
  EXECUTE IMMEDIATE 'CREATE USER unijud_app IDENTIFIED BY "$judicial" DEFAULT TABLESPACE USERS QUOTA UNLIMITED ON USERS';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE = -01920 THEN
      EXECUTE IMMEDIATE 'ALTER USER unijud_app IDENTIFIED BY "$judicial"';
    ELSE RAISE;
    END IF;
END;
/
GRANT CONNECT, RESOURCE TO unijud_app;

BEGIN
  EXECUTE IMMEDIATE 'CREATE USER audit_owner IDENTIFIED BY "$owner" DEFAULT TABLESPACE USERS QUOTA UNLIMITED ON USERS';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE = -01920 THEN
      EXECUTE IMMEDIATE 'ALTER USER audit_owner IDENTIFIED BY "$owner"';
    ELSE RAISE;
    END IF;
END;
/
GRANT CONNECT, RESOURCE TO audit_owner;

BEGIN
  EXECUTE IMMEDIATE 'CREATE USER audit_writer IDENTIFIED BY "$writer"';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE = -01920 THEN
      EXECUTE IMMEDIATE 'ALTER USER audit_writer IDENTIFIED BY "$writer"';
    ELSE RAISE;
    END IF;
END;
/
GRANT CONNECT TO audit_writer;

BEGIN
  EXECUTE IMMEDIATE 'CREATE USER audit_reader IDENTIFIED BY "$reader"';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE = -01920 THEN
      EXECUTE IMMEDIATE 'ALTER USER audit_reader IDENTIFIED BY "$reader"';
    ELSE RAISE;
    END IF;
END;
/
GRANT CONNECT TO audit_reader;
EXIT;
"@

Invoke-OracleSql $currentSys $provisionSql
Write-Host 'Usuarios PoC creados o rotados en PDB.'

foreach ($pair in @(
        @{ User = 'sys'; Secret = 'ORACLE_PASSWORD'; Sysdba = $true }
        @{ User = 'unijud_app'; Secret = 'ORACLE_JUDICIAL_PASSWORD' }
        @{ User = 'audit_owner'; Secret = 'POC_AUDIT_DB_OWNER_PASSWORD' }
        @{ User = 'audit_writer'; Secret = 'POC_AUDIT_DB_WRITER_PASSWORD' }
        @{ User = 'audit_reader'; Secret = 'POC_AUDIT_DB_READER_PASSWORD' })) {
    $sysdba = [bool]$pair.Sysdba
    if (-not (Test-OracleLogin $pair.User $newValues[$pair.Secret] -Sysdba:$sysdba)) {
        throw "Verificación fallida para $($pair.User) tras la rotación."
    }
    Write-Host "Verificado login: $($pair.User)"
}

$kekPath = Get-UnijudSecretPath -Name 'POC_KEK_V1' -Layout $layout
if (-not (Test-Path -LiteralPath $kekPath -PathType Leaf)) {
    $newValues['POC_KEK_V1'] = New-DbSecret 'POC_KEK_V1'
    $staging = "$kekPath.new"
    [System.IO.File]::WriteAllText($staging, $newValues['POC_KEK_V1'])
    Move-Item -LiteralPath $staging -Destination $kekPath -Force
    Write-Host 'Generado POC_KEK_V1 en docker-secrets/crypto (no existía).'
}

foreach ($name in $dbSecretNames) {
    Write-SecretFile $name $newValues[$name]
}
Write-Host 'ORACLE_PASSWORD (SYS) se conservó; no se rota en PDB containerizado.'

$jdbcBase = "jdbc:oracle:thin:@//$JdbcHost/$ServiceName"
if (Test-Path -LiteralPath $jar -PathType Leaf) {
    $env:POC_AUDIT_JDBC_URL = $jdbcBase
    $env:POC_AUDIT_DB_OWNER_PASSWORD = $newValues['POC_AUDIT_DB_OWNER_PASSWORD']
    $env:POC_AUDIT_DB_WRITER_PASSWORD = $newValues['POC_AUDIT_DB_WRITER_PASSWORD']
    $env:POC_AUDIT_DB_READER_PASSWORD = $newValues['POC_AUDIT_DB_READER_PASSWORD']
    $javaHome = Join-Path $projectRoot '.tools/jdk-25.0.5.1+2'
    $java = if (Test-Path -LiteralPath (Join-Path $javaHome 'bin/java.exe')) {
        Join-Path $javaHome 'bin/java.exe'
    } else {
        'java'
    }
    & $java -jar $jar --provision-audit
    Remove-Item Env:POC_AUDIT_JDBC_URL, Env:POC_AUDIT_DB_OWNER_PASSWORD, Env:POC_AUDIT_DB_WRITER_PASSWORD, Env:POC_AUDIT_DB_READER_PASSWORD -ErrorAction SilentlyContinue
    Write-Host 'Bitácora Oracle provisionada (esquema, grants y sinónimos).'
} else {
    Write-Warning "No se encontró $jar; ejecuta provision-audit al arrancar la app."
}

$verifiedUtc = (Get-Date).ToUniversalTime().ToString('yyyy-MM-dd HH:mm:ss')
$report = @"
# Perfiles de BD Oracle — verificados

Generado (UTC): $verifiedUtc  
Contenedor: ``$ContainerName``  
PDB: ``$ServiceName``  
Listener: ``$JdbcHost``

> Claves en ``.poc/docker-secrets/bd/`` (Oracle). **No versionar.**

## Perfiles

| Perfil | Usuario Oracle | Archivo secreto | JDBC (ejemplo) | Verificado |
| --- | --- | --- | --- | --- |
| Administración SYS | ``SYS`` | ``ORACLE_PASSWORD`` | ``$jdbcBase`` (as sysdba) | sí (sin rotar) |
| Judicial / Flyway | ``UNIJUD_APP`` | ``ORACLE_JUDICIAL_PASSWORD`` | ``$jdbcBase`` | sí |
| Bitácora propietario | ``AUDIT_OWNER`` | ``POC_AUDIT_DB_OWNER_PASSWORD`` | ``$jdbcBase`` | sí |
| Bitácora escritura | ``AUDIT_WRITER`` | ``POC_AUDIT_DB_WRITER_PASSWORD`` | ``$jdbcBase`` | sí |
| Bitácora lectura | ``AUDIT_READER`` | ``POC_AUDIT_DB_READER_PASSWORD`` | ``$jdbcBase`` | sí |

## Valores rotados (sintéticos)

| Archivo | Valor |
| --- | --- |
| ORACLE_PASSWORD | *(sin cambio; ver archivo)* |
| ORACLE_JUDICIAL_PASSWORD | $($newValues['ORACLE_JUDICIAL_PASSWORD']) |
| POC_AUDIT_DB_OWNER_PASSWORD | $($newValues['POC_AUDIT_DB_OWNER_PASSWORD']) |
| POC_AUDIT_DB_WRITER_PASSWORD | $($newValues['POC_AUDIT_DB_WRITER_PASSWORD']) |
| POC_AUDIT_DB_READER_PASSWORD | $($newValues['POC_AUDIT_DB_READER_PASSWORD']) |

## Spring Boot (local)

``````powershell
`$env:SPRING_PROFILES_ACTIVE = 'oracle'
`$env:SPRING_DATASOURCE_URL = '$jdbcBase'
`$env:SPRING_DATASOURCE_USERNAME = 'UNIJUD_APP'
`$env:SPRING_DATASOURCE_PASSWORD = (Get-Content .poc/docker-secrets/bd/ORACLE_JUDICIAL_PASSWORD -Raw).Trim()
`$env:POC_AUDIT_JDBC_URL = '$jdbcBase'
`$env:POC_AUDIT_DB_WRITER_PASSWORD = (Get-Content .poc/docker-secrets/bd/POC_AUDIT_DB_WRITER_PASSWORD -Raw).Trim()
`$env:POC_AUDIT_DB_READER_PASSWORD = (Get-Content .poc/docker-secrets/bd/POC_AUDIT_DB_READER_PASSWORD -Raw).Trim()
``````

## Cuentas de sistema (sin rotar en este script)

Login HTTP: ``POC_LOGIN_PASSWORD``, ``POC_RESERVED_*``, ``POC_AUDITOR_PASSWORD``, ``POC_ADMIN_PASSWORD``, ``POC_SOPORTE_PASSWORD``.
"@
[System.IO.File]::WriteAllText($reportPath, $report)
Write-Host ''
Write-Host "Rotación y verificación completadas. Informe: $reportPath"
