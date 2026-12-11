#Requires -Version 7.4
[CmdletBinding()]
param([string]$Results, [switch]$LargeAttachment)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$projectRoot = Split-Path -Parent $PSScriptRoot
$runId = [guid]::NewGuid()
if (-not $Results) {
    $Results = Join-Path $projectRoot "backend/target/b08/$runId"
}
$Results = [IO.Path]::GetFullPath($Results)
if (Test-Path -LiteralPath $Results) {
    throw 'Usa una ruta de resultados nueva para cada medición de B08.'
}
$tlsDirectory = New-Item -ItemType Directory -Path (Join-Path $projectRoot ".poc/b08-$runId")
$tlsFile = Join-Path $tlsDirectory.FullName 'loopback.p12'
$saved = @{}
try {
    foreach ($variable in (Get-ChildItem Env: | Where-Object Name -Match '^(POC_|SPRING_)')) {
        $saved[$variable.Name] = $variable.Value
        [Environment]::SetEnvironmentVariable($variable.Name, $null, 'Process')
    }
    $tools = & (Join-Path $PSScriptRoot 'bootstrap.ps1') -PassThru
    $settings = @{
        JAVA_HOME = $tools.Java
        UNIJUD_B08_TLS_STORE = $tlsFile
        UNIJUD_B08_TLS_PASSWORD = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
        UNIJUD_B08_RESULTS = $Results
        UNIJUD_B08_LARGE_ATTACHMENT = $(if ($LargeAttachment) { 'true' } else { 'false' })
    }
    foreach ($setting in $settings.GetEnumerator()) {
        $saved[$setting.Key] = [Environment]::GetEnvironmentVariable($setting.Key, 'Process')
        [Environment]::SetEnvironmentVariable($setting.Key, $setting.Value, 'Process')
    }
    $keyArgs = @('-genkeypair', '-alias', 'benchmark', '-dname', 'CN=localhost', '-ext', 'SAN=ip:127.0.0.1',
        '-keyalg', 'RSA', '-keysize', '2048', '-validity', '1', '-storetype', 'PKCS12', '-keystore', $tlsFile,
        '-storepass:env', 'UNIJUD_B08_TLS_PASSWORD')
    & (Join-Path $tools.Java 'bin/keytool.exe') @keyArgs
    $mavenArgs = @('-B', '-ntp', "-Dmaven.repo.local=$(Join-Path $tools.Cache 'maven')",
        '-f', (Join-Path $projectRoot 'backend/pom.xml'), '-Dtest=AuditIntegrationTest#measuresPublicAndDelegatedContentOverHttps', 'test')
    & (Join-Path $tools.Maven 'bin/mvn.cmd') @mavenArgs
    Write-Host "Resultados B08: $Results"
} finally {
    foreach ($setting in $saved.GetEnumerator()) {
        [Environment]::SetEnvironmentVariable($setting.Key, $setting.Value, 'Process')
    }
    if (Test-Path -LiteralPath $tlsFile) {
        Remove-Item -LiteralPath $tlsFile
    }
    Remove-Item -LiteralPath $tlsDirectory.FullName
}
