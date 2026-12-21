#Requires -Version 5.1
[CmdletBinding()]
param(
    [string]$ContainerName = 'poc-oracle19c',
    [string]$DockerContext = 'desktop-linux'
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $PSScriptRoot 'secrets-layout.ps1')
$layout = Initialize-UnijudSecretLayout -ProjectRoot $projectRoot
$path = Get-UnijudSecretPath -Name 'ORACLE_PASSWORD' -Layout $layout

if (-not (docker --context $DockerContext ps -q -f "name=^/${ContainerName}$")) {
    Write-Host "Contenedor $ContainerName no está en ejecución."
    exit 1
}

$password = [System.IO.File]::ReadAllText($path).TrimEnd("`r", "`n")
$sql = @'
SET FEEDBACK OFF HEADING OFF PAGESIZE 0
WHENEVER SQLERROR EXIT SQL.SQLCODE
SELECT 'OK' FROM dual;
EXIT;
'@

$tests = @(
    @{ Label = 'SYS sysdba PDB unijudpdb'; Connect = "sys/$password@localhost:11521/unijudpdb as sysdba" }
    @{ Label = 'SYS sysdba CDB UNIJUD'; Connect = "sys/$password@localhost:11521/UNIJUD as sysdba" }
)

foreach ($test in $tests) {
    $out = ($sql | docker --context $DockerContext exec -i $ContainerName sqlplus -s $test.Connect 2>&1) -join ' '
    $ok = $out -match '\bOK\b'
    Write-Host "$( $test.Label ): $(if ($ok) { 'OK' } else { 'FALLO' })"
}

$tcp = Test-NetConnection -ComputerName 127.0.0.1 -Port 11521 -WarningAction SilentlyContinue
Write-Host "TCP 127.0.0.1:11521 desde Windows: $(if ($tcp.TcpTestSucceeded) { 'OK' } else { 'FALLO' })"
Write-Host 'Clave en archivo: longitud' $password.Length '(esperado 24 hex para SYS generado por oracle.ps1)'
Write-Host 'Guía cliente: docker/docs/CONNECT-ORACLE-ADMIN.md'
