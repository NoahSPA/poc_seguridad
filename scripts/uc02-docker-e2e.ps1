#Requires -Version 5.1
<#
.SYNOPSIS
  E2E UC-02 contra el backend Docker, confiando en el certificado TLS ya emitido.
#>
[CmdletBinding()]
param(
    [string]$BaseUrl = 'https://127.0.0.1:8443',
    [string]$Container = 'unijud-app',
    [string]$RitPermitido = 'C-310-2026',
    [string]$SecretsRoot = ''
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'totp-code.ps1')
$projectRoot = Split-Path -Parent $PSScriptRoot
if (-not $SecretsRoot) {
    $SecretsRoot = Join-Path $projectRoot '.poc\docker-secrets\sistema'
}

$certDir = Join-Path $projectRoot 'evidence\authorization\uc02-run'
New-Item -ItemType Directory -Force -Path $certDir | Out-Null
$cert = Join-Path $certDir 'localhost.pem'
$jarCivil = Join-Path $certDir 'civil.jar'
$jarLabor = Join-Path $certDir 'labor.jar'
$jarAdmin = Join-Path $certDir 'admin.jar'

function Read-Secret([string]$Name) {
    $path = Join-Path $SecretsRoot $Name
    if (-not (Test-Path -LiteralPath $path)) {
        throw "Falta el secreto sintético $Name"
    }
    return (Get-Content -LiteralPath $path -Raw).Trim()
}

function Invoke-Api {
    param(
        [Parameter(Mandatory)][string]$Method,
        [Parameter(Mandatory)][string]$Path,
        [Parameter(Mandatory)][string]$Jar,
        [string]$Body,
        [string]$ContentType,
        [hashtable]$Headers = @{}
    )
    $curlArgs = @(
        '--silent', '--show-error', '--cacert', $cert,
        '--cookie', $Jar, '--cookie-jar', $Jar,
        '-o', '-', '-w', "`n__STATUS__:%{http_code}",
        '-X', $Method, "$BaseUrl$Path"
    )
    foreach ($name in $Headers.Keys) {
        $curlArgs += @('-H', "${name}: $($Headers[$name])")
    }
    if ($Body) {
        $curlArgs += @('--data-binary', $Body)
        if ($ContentType) { $curlArgs += @('-H', "Content-Type: $ContentType") }
    }
    $raw = & curl.exe @curlArgs
    if ($LASTEXITCODE -ne 0) { throw "curl terminó $LASTEXITCODE en $Method $Path" }
    $text = ($raw | Out-String)
    $mark = $text.LastIndexOf('__STATUS__:')
    if ($mark -lt 0) { throw "Respuesta sin estado en $Method $Path" }
    return @{
        Status = [int]$text.Substring($mark + 11).Trim()
        Body = $text.Substring(0, $mark).Trim()
    }
}

function Get-Csrf([string]$Jar) {
    $response = Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $Jar
    if ($response.Status -ne 200) { throw "CSRF respondió $($response.Status)" }
    return ($response.Body | ConvertFrom-Json)
}

function Enter-Account([string]$User, [string]$PasswordFile, [string]$TotpFile, [string]$Jar) {
    if (Test-Path $Jar) { Remove-Item $Jar }
    $csrf = Get-Csrf $Jar
    $otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret $TotpFile)
    $body = 'username=' + [uri]::EscapeDataString($User) +
        '&password=' + [uri]::EscapeDataString((Read-Secret $PasswordFile)) +
        '&otp=' + [uri]::EscapeDataString($otp)
    $login = Invoke-Api -Method POST -Path '/api/v1/sesion' -Jar $Jar -Body $body `
        -ContentType 'application/x-www-form-urlencoded' `
        -Headers @{ $csrf.headerName = $csrf.token }
    return $login.Status
}

Write-Host 'Conservando el certificado TLS del contenedor'
# docker cp falla con el pem de este contenedor; la lectura no regenera la clave.
$pem = (docker exec $Container cat /tmp/unijud-tls/localhost.pem | Out-String).Trim()
if ($LASTEXITCODE -ne 0 -or $pem -notlike '*BEGIN CERTIFICATE*') {
    throw 'No se pudo leer localhost.pem. El certificado no se regenera desde este arnés.'
}
[System.IO.File]::WriteAllText($cert, $pem + "`n")
$fingerprint = (Get-FileHash -Algorithm SHA256 -Path $cert).Hash

$civil = Enter-Account 'lector-civil' 'POC_RESERVED_CIVIL_PASSWORD' 'POC_RESERVED_CIVIL_TOTP_SECRET' $jarCivil
$permitido = Invoke-Api -Method GET -Path "/api/v1/causas/reservadas?rit=$RitPermitido" -Jar $jarCivil
$labor = Enter-Account 'lector-laboral' 'POC_RESERVED_LABOR_PASSWORD' 'POC_RESERVED_LABOR_TOTP_SECRET' $jarLabor
$otroTribunal = Invoke-Api -Method GET -Path "/api/v1/causas/reservadas?rit=$RitPermitido" -Jar $jarLabor
$admin = Enter-Account 'admin-demo' 'POC_ADMIN_PASSWORD' 'POC_ADMIN_TOTP_SECRET' $jarAdmin
$csrfAdmin = Get-Csrf $jarAdmin
$revocacionJson = Join-Path $certDir 'revocacion.json'
[System.IO.File]::WriteAllText($revocacionJson, '{"usuario":"lector-civil"}')
$revocacion = Invoke-Api -Method POST -Path '/api/v1/sesion/revocacion' -Jar $jarAdmin `
    -Body "@$revocacionJson" -ContentType 'application/json' `
    -Headers @{ $csrfAdmin.headerName = $csrfAdmin.token }
$despues = Invoke-Api -Method GET -Path "/api/v1/causas/reservadas?rit=$RitPermitido" -Jar $jarCivil

$report = [ordered]@{
    utc = [datetime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ')
    certificadoSha256 = $fingerprint
    loginCivil = $civil
    accesoPermitido = $permitido.Status
    cuerpoPermitido = $permitido.Body
    loginLaboral = $labor
    denegacionTribunal = $otroTribunal.Status
    cuerpoDenegado = $otroTribunal.Body.Length
    loginAdmin = $admin
    revocacion = $revocacion.Status
    accesoTrasRevocacion = $despues.Status
}
$report | ConvertTo-Json | Set-Content -Encoding utf8 (Join-Path $certDir 'resultado.json')
$report | ConvertTo-Json
Remove-Item -Force $jarCivil, $jarLabor, $jarAdmin, $revocacionJson -ErrorAction SilentlyContinue
