#Requires -Version 7.4
[CmdletBinding()]
param(
    [switch]$BuildOnly,
    [switch]$SkipBuild,
    [switch]$ManagedRuntime,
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
. (Join-Path $PSScriptRoot 'totp-code.ps1')
. (Join-Path $projectRoot 'docker/scripts/secrets-layout.ps1')
function Read-UnijudSecretFile {
    param([Parameter(Mandatory)][string]$Name, $Layout)
    $path = Get-UnijudSecretPath -Name $Name -Layout $Layout
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) {
        throw "Falta $Name en .poc/docker-secrets. Configura las credenciales del Oracle aislado según la Guía Rápida."
    }
    return ([System.IO.File]::ReadAllText($path)).Trim()
}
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
    if (!$SkipBuild) {
        $buildParent = (New-Item -ItemType Directory -Force -Path (Join-Path $projectRoot '.poc')).FullName
        $buildName = 'backend-ui-' + [guid]::NewGuid().ToString('N')
        $buildFrontend = (New-Item -ItemType Directory -Path (Join-Path $buildParent $buildName)).FullName
        try {
            # Keep npm ci away from native binaries used by a running Angular dev server.
            foreach ($entry in 'package.json', 'package-lock.json', 'angular.json', 'tsconfig.json', 'src') {
                Copy-Item -LiteralPath (Join-Path $frontend $entry) -Destination $buildFrontend -Recurse
            }
            Push-Location -LiteralPath $buildFrontend
            try {
                & $node $npm ci --ignore-scripts --no-audit --no-fund --cache (Join-Path $tools.Cache 'npm')
                & $node $npm run build
            } finally {
                Pop-Location
            }
            $browserDist = Join-Path $buildFrontend 'dist/unijud/browser'
            if (!(Test-Path -LiteralPath (Join-Path $browserDist 'index.html') -PathType Leaf)) {
                throw "Angular no generó index.html en $browserDist."
            }
            & $maven -B -ntp "-Dmaven.repo.local=$(Join-Path $tools.Cache 'maven')" "-Dunijud.frontend.dist=$browserDist" -f $pom clean verify
        } finally {
            $resolvedBuild = Get-Item -LiteralPath $buildFrontend -Force -ErrorAction SilentlyContinue
            if ($resolvedBuild -and $resolvedBuild.Parent.FullName -eq $buildParent -and $resolvedBuild.Name -eq $buildName -and
                !$resolvedBuild.LinkType) {
                Remove-Item -LiteralPath $resolvedBuild.FullName -Recurse -Force -ErrorAction Continue
            }
        }
    }
    if (!(Test-Path -LiteralPath $jar -PathType Leaf)) { throw "Falta el JAR. Ejecuta .\scripts\start.ps1 -BuildOnly." }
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

$runPath = if ($ManagedRuntime) { ".poc/runtime/backend-tls-$PID" } else { ".poc/$([guid]::NewGuid().ToString('N'))" }
$runDirectory = (New-Item -ItemType Directory -Force -Path (Join-Path $projectRoot $runPath)).FullName
$keyStore = Join-Path $runDirectory 'localhost.p12'
$certificate = Join-Path $runDirectory 'localhost.pem'
$previousSpringProfiles = $env:SPRING_PROFILES_ACTIVE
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
$previousAuditJdbc = $env:POC_AUDIT_JDBC_URL
$previousAuditWriter = $env:POC_AUDIT_DB_WRITER_PASSWORD
$previousAuditReader = $env:POC_AUDIT_DB_READER_PASSWORD
$previousDatasourceUrl = $env:SPRING_DATASOURCE_URL
$previousDatasourceUser = $env:SPRING_DATASOURCE_USERNAME
$previousDatasourcePassword = $env:SPRING_DATASOURCE_PASSWORD
$previousAuditor = $env:POC_AUDITOR_PASSWORD
$secretLayout = Initialize-UnijudSecretLayout -ProjectRoot $projectRoot
try {
    $env:SPRING_PROFILES_ACTIVE = 'oracle'
    if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_URL)) {
        $env:SPRING_DATASOURCE_URL = 'jdbc:oracle:thin:@//127.0.0.1:1521/UNIJUDPDB'
    }
    if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_USERNAME)) {
        $env:SPRING_DATASOURCE_USERNAME = 'UNIJUD_APP'
    }
    if ([string]::IsNullOrWhiteSpace($env:SPRING_DATASOURCE_PASSWORD)) {
        $env:SPRING_DATASOURCE_PASSWORD = Read-UnijudSecretFile 'ORACLE_JUDICIAL_PASSWORD' $secretLayout
    }
    if ([string]::IsNullOrWhiteSpace($env:POC_AUDIT_JDBC_URL)) {
        $env:POC_AUDIT_JDBC_URL = $env:SPRING_DATASOURCE_URL
    }
    if ([string]::IsNullOrWhiteSpace($env:POC_AUDIT_DB_WRITER_PASSWORD)) {
        $env:POC_AUDIT_DB_WRITER_PASSWORD = Read-UnijudSecretFile 'POC_AUDIT_DB_WRITER_PASSWORD' $secretLayout
    }
    if ([string]::IsNullOrWhiteSpace($env:POC_AUDIT_DB_READER_PASSWORD)) {
        $env:POC_AUDIT_DB_READER_PASSWORD = Read-UnijudSecretFile 'POC_AUDIT_DB_READER_PASSWORD' $secretLayout
    }
    Remove-Item Env:POC_AUDIT_DB_PATH -ErrorAction SilentlyContinue
    if ($AuditFixtures) {
        $env:POC_AUDIT_DB_OWNER_PASSWORD = Read-UnijudSecretFile 'POC_AUDIT_DB_OWNER_PASSWORD' $secretLayout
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

    $port = if ($env:SERVER_PORT) { $env:SERVER_PORT } else { 8443 }
    Write-Host "Inicia sesión como consulta-demo en https://127.0.0.1:$port/ con clave y código TOTP"
    Write-Host "Certificado TLS local para esta ejecución: $certificate"
    $env:POC_LOGIN_PASSWORD = [System.Net.NetworkCredential]::new('', $LoginPassword).Password
    if ($null -ne $CivilPassword) {
        $env:POC_RESERVED_CIVIL_PASSWORD = [System.Net.NetworkCredential]::new('', $CivilPassword).Password
    }
    if ($null -ne $LaborPassword) {
        $env:POC_RESERVED_LABOR_PASSWORD = [System.Net.NetworkCredential]::new('', $LaborPassword).Password
    }
    $env:POC_CRYPTO_EPHEMERAL_KEK = 'false'
    $kekPath = Get-UnijudSecretPath -Name 'POC_KEK_V1' -Layout $secretLayout
    if (Test-Path -LiteralPath $kekPath -PathType Leaf) {
        $env:POC_KEK_V1 = ([System.IO.File]::ReadAllText($kekPath)).Trim()
    }
    if ($EncryptedFixtures) {
        $env:POC_CRYPTO_SEED_FIXTURES = 'true'
        if ([string]::IsNullOrWhiteSpace($env:POC_KEK_V1)) {
            throw 'Falta POC_KEK_V1 en .poc/docker-secrets/crypto. Oracle no recibe una clave temporal.'
        }
    }
    $previousTotp = @{}
    foreach ($pair in @(
            @{ Password = 'POC_LOGIN_PASSWORD'; Totp = 'POC_LOGIN_TOTP_SECRET' },
            @{ Password = 'POC_RESERVED_CIVIL_PASSWORD'; Totp = 'POC_RESERVED_CIVIL_TOTP_SECRET' },
            @{ Password = 'POC_RESERVED_LABOR_PASSWORD'; Totp = 'POC_RESERVED_LABOR_TOTP_SECRET' },
            @{ Password = 'POC_AUDITOR_PASSWORD'; Totp = 'POC_AUDITOR_TOTP_SECRET' },
            @{ Password = 'POC_ADMIN_PASSWORD'; Totp = 'POC_ADMIN_TOTP_SECRET' },
            @{ Password = 'POC_SOPORTE_PASSWORD'; Totp = 'POC_SOPORTE_TOTP_SECRET' }
        )) {
        if (-not (Get-Item -Path "Env:$($pair.Password)" -ErrorAction SilentlyContinue)) { continue }
        $previousTotp[$pair.Totp] = [Environment]::GetEnvironmentVariable($pair.Totp, 'Process')
        $current = $previousTotp[$pair.Totp]
        if ([string]::IsNullOrWhiteSpace($current)) {
            $totpPath = Get-UnijudSecretPath -Name $pair.Totp -Layout $secretLayout
            if (Test-Path -LiteralPath $totpPath -PathType Leaf) {
                $current = ([System.IO.File]::ReadAllText($totpPath)).Trim()
            } else {
                $current = ConvertTo-UnijudBase32 -Bytes ([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(20))
                New-Item -ItemType File -Path $totpPath -Value $current | Out-Null
            }
            Set-Item -Path "Env:$($pair.Totp)" -Value $current
            Write-Host "Archivo TOTP para $($pair.Totp): $totpPath. Usa scripts/totp-code.ps1 -SecretFile en una sesión privada."
        }
    }
    & $java -jar $jar
} finally {
    $env:SPRING_PROFILES_ACTIVE = $previousSpringProfiles
    $env:SPRING_DATASOURCE_URL = $previousDatasourceUrl
    $env:SPRING_DATASOURCE_USERNAME = $previousDatasourceUser
    $env:SPRING_DATASOURCE_PASSWORD = $previousDatasourcePassword
    $env:POC_AUDIT_JDBC_URL = $previousAuditJdbc
    $env:POC_AUDIT_DB_WRITER_PASSWORD = $previousAuditWriter
    $env:POC_AUDIT_DB_READER_PASSWORD = $previousAuditReader
    $env:POC_AUDIT_DB_OWNER_PASSWORD = $previousAuditOwner
    $env:POC_AUDIT_DB_PATH = $previousAuditPath
    $env:POC_AUDITOR_PASSWORD = $previousAuditor
    $env:POC_KEK_V1 = $previousKek
    $env:POC_CRYPTO_SEED_FIXTURES = $previousSeedFixtures
    $env:POC_CRYPTO_EPHEMERAL_KEK = $previousEphemeralKek
    $env:POC_LOGIN_PASSWORD = $previousLoginPassword
    if ($previousTotp) {
        foreach ($entry in $previousTotp.GetEnumerator()) {
            [Environment]::SetEnvironmentVariable($entry.Key, $entry.Value, 'Process')
        }
    }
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
