#Requires -Version 7.4
[CmdletBinding()]
param(
    [switch]$BuildOnly,
    [securestring]$LoginPassword,
    [switch]$ReservedFixtures,
    [switch]$EncryptedFixtures,
    [switch]$AuditFixtures,
    [securestring]$CivilPassword,
    [securestring]$LaborPassword,
    [securestring]$AuditorPassword
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$projectRoot = Split-Path -Parent $PSScriptRoot
$previousPath = $env:Path
$previousJava = $env:JAVA_HOME
$externalSecrets = @{}
try {
    foreach ($variable in (Get-ChildItem Env: | Where-Object Name -Match '^POC_(KEK_V[1-9][0-9]{0,8}|AUDIT_DB_(OWNER|WRITER|READER)_PASSWORD|(ADMIN|SOPORTE)_PASSWORD)$')) {
        $externalSecrets[$variable.Name] = $variable.Value
        [Environment]::SetEnvironmentVariable($variable.Name, $null, 'Process')
    }

    $tools = & (Join-Path $PSScriptRoot 'bootstrap.ps1') -PassThru
    $node = Join-Path $tools.Node 'node.exe'
    $npm = Join-Path $tools.Node 'node_modules/npm/bin/npm-cli.js'
    $java = Join-Path $tools.Java 'bin/java.exe'
    $keytool = Join-Path $tools.Java 'bin/keytool.exe'
    $maven = Join-Path $tools.Maven 'bin/mvn.cmd'
    $frontend = Join-Path $projectRoot 'frontend'
    $pom = Join-Path $projectRoot 'backend/pom.xml'
    $jar = Join-Path $projectRoot 'backend/target/unijud-poc-0.1.0-SNAPSHOT.jar'

    $env:Path = "$($tools.Node);$previousPath"
    $env:JAVA_HOME = $tools.Java
    Push-Location -LiteralPath $frontend
    try {
        & $node $npm ci --ignore-scripts --no-audit --no-fund --cache (Join-Path $tools.Cache 'npm')
        & $node $npm run build
    } finally {
        Pop-Location
    }
    & $maven -B -ntp "-Dmaven.repo.local=$(Join-Path $tools.Cache 'maven')" -f $pom clean verify
} finally {
    $env:JAVA_HOME = $previousJava
    $env:Path = $previousPath
    foreach ($variable in $externalSecrets.GetEnumerator()) {
        [Environment]::SetEnvironmentVariable($variable.Key, $variable.Value, 'Process')
    }
}

if ($BuildOnly) { return }

if ($null -eq $LoginPassword) {
    $LoginPassword = Read-Host 'Clave sintética para consulta-demo (15 a 128 caracteres)' -AsSecureString
}
if ($ReservedFixtures) {
    if ($null -eq $CivilPassword) {
        $CivilPassword = Read-Host 'Clave sintética distinta para lector-civil' -AsSecureString
    }
    if ($null -eq $LaborPassword) {
        $LaborPassword = Read-Host 'Clave sintética distinta para lector-laboral' -AsSecureString
    }
}
if ($AuditFixtures -and $null -eq $AuditorPassword) {
    $AuditorPassword = Read-Host 'Clave sintética distinta para auditor-demo' -AsSecureString
}

$runName = [guid]::NewGuid().ToString('N')
$runDirectory = (New-Item -ItemType Directory -Force -Path (Join-Path $projectRoot ".poc/$runName")).FullName
$keyStore = Join-Path $runDirectory 'localhost.p12'
$certificate = Join-Path $runDirectory 'localhost.pem'
$previousTlsPassword = $env:POC_TLS_PASSWORD
$previousTlsKeyStore = $env:POC_TLS_KEYSTORE
$previousLoginPassword = $env:POC_LOGIN_PASSWORD
$previousCivilPassword = $env:POC_RESERVED_CIVIL_PASSWORD
$previousLaborPassword = $env:POC_RESERVED_LABOR_PASSWORD
$previousSeedFixtures = $env:POC_CRYPTO_SEED_FIXTURES
$previousKek = $env:POC_KEK_V1
$previousEphemeralKek = $env:POC_CRYPTO_EPHEMERAL_KEK
$previousAuditOwner = $env:POC_AUDIT_DB_OWNER_PASSWORD
$previousAuditPath = $env:POC_AUDIT_DB_PATH
$previousAuditor = $env:POC_AUDITOR_PASSWORD
try {
    if ($AuditFixtures) {
        if (-not $env:POC_AUDIT_DB_PATH) {
            $env:POC_AUDIT_DB_PATH = Join-Path $projectRoot '.poc/audit/eventos'
        }
        & $java -jar $jar --provision-audit
    }
    Remove-Item Env:POC_AUDIT_DB_OWNER_PASSWORD -ErrorAction SilentlyContinue
    if ($null -ne $AuditorPassword) {
        $env:POC_AUDITOR_PASSWORD = [System.Net.NetworkCredential]::new('', $AuditorPassword).Password
    }
    $env:POC_TLS_PASSWORD = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    $env:POC_TLS_KEYSTORE = ([Uri]$keyStore).AbsoluteUri
    & $keytool -genkeypair -alias localhost -dname 'CN=localhost' -ext 'SAN=dns:localhost,ip:127.0.0.1' `
        -keyalg RSA -keysize 2048 -validity 1 -storetype PKCS12 -keystore $keyStore -storepass:env POC_TLS_PASSWORD
    & $keytool -exportcert -rfc -alias localhost -keystore $keyStore -storepass:env POC_TLS_PASSWORD -file $certificate

    Write-Host 'Inicia sesión como consulta-demo en https://127.0.0.1:8443/ cuando arranque Spring Boot'
    Write-Host "Certificado TLS local para esta ejecución: $certificate"
    $env:POC_LOGIN_PASSWORD = [System.Net.NetworkCredential]::new('', $LoginPassword).Password
    if ($null -ne $CivilPassword) {
        $env:POC_RESERVED_CIVIL_PASSWORD = [System.Net.NetworkCredential]::new('', $CivilPassword).Password
    }
    if ($null -ne $LaborPassword) {
        $env:POC_RESERVED_LABOR_PASSWORD = [System.Net.NetworkCredential]::new('', $LaborPassword).Password
    }
    if ($EncryptedFixtures) {
        $env:POC_CRYPTO_SEED_FIXTURES = 'true'
        if ((-not $env:POC_ACTIVE_KEK_VERSION -or $env:POC_ACTIVE_KEK_VERSION -ceq 'V1') -and -not $env:POC_KEK_V1 -and
            (-not $env:SPRING_DATASOURCE_URL -or $env:SPRING_DATASOURCE_URL -ceq 'jdbc:h2:mem:unijud')) {
            $env:POC_KEK_V1 = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
            $env:POC_CRYPTO_EPHEMERAL_KEK = 'true'
        }
    }
    & $java -jar $jar
} finally {
    $env:POC_AUDIT_DB_OWNER_PASSWORD = $previousAuditOwner
    $env:POC_AUDIT_DB_PATH = $previousAuditPath
    $env:POC_AUDITOR_PASSWORD = $previousAuditor
    $env:POC_KEK_V1 = $previousKek
    $env:POC_CRYPTO_SEED_FIXTURES = $previousSeedFixtures
    $env:POC_CRYPTO_EPHEMERAL_KEK = $previousEphemeralKek
    $env:POC_LOGIN_PASSWORD = $previousLoginPassword
    $env:POC_RESERVED_CIVIL_PASSWORD = $previousCivilPassword
    $env:POC_RESERVED_LABOR_PASSWORD = $previousLaborPassword
    $env:POC_TLS_PASSWORD = $previousTlsPassword
    $env:POC_TLS_KEYSTORE = $previousTlsKeyStore
    foreach ($temporaryFile in @($keyStore, $certificate)) {
        if (Test-Path -LiteralPath $temporaryFile -PathType Leaf) {
            Remove-Item -LiteralPath $temporaryFile -Force
        }
    }
    Remove-Item -LiteralPath $runDirectory -Force
}
