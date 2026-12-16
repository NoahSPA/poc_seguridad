#Requires -Version 5.1
$ErrorActionPreference = 'Stop'

function Initialize-UnijudSecretLayout {
    param([string]$ProjectRoot)

    $root = Join-Path $ProjectRoot '.poc/docker-secrets'
    $bd = Join-Path $root 'bd'
    $sistema = Join-Path $root 'sistema'
    $crypto = Join-Path $root 'crypto'

    [void][System.IO.Directory]::CreateDirectory($bd)
    [void][System.IO.Directory]::CreateDirectory($sistema)
    [void][System.IO.Directory]::CreateDirectory($crypto)

    $dbNames = @(
        'ORACLE_PASSWORD'
        'ORACLE_JUDICIAL_PASSWORD'
        'POC_AUDIT_DB_OWNER_PASSWORD'
        'POC_AUDIT_DB_WRITER_PASSWORD'
        'POC_AUDIT_DB_READER_PASSWORD'
    )
    $sistemaNames = @(
        'POC_LOGIN_PASSWORD'
        'POC_RESERVED_CIVIL_PASSWORD'
        'POC_RESERVED_LABOR_PASSWORD'
        'POC_AUDITOR_PASSWORD'
        'POC_ADMIN_PASSWORD'
        'POC_SOPORTE_PASSWORD'
        'POC_SEGURIDAD_PASSWORD'
        'POC_TRIBUNAL_PASSWORD'
        'POC_INGRESADOR_PASSWORD'
        'POC_TRAMITADOR_PASSWORD'
        'POC_LOGIN_TOTP_SECRET'
        'POC_RESERVED_CIVIL_TOTP_SECRET'
        'POC_RESERVED_LABOR_TOTP_SECRET'
        'POC_AUDITOR_TOTP_SECRET'
        'POC_ADMIN_TOTP_SECRET'
        'POC_SOPORTE_TOTP_SECRET'
        'POC_SEGURIDAD_TOTP_SECRET'
        'POC_TRIBUNAL_TOTP_SECRET'
        'POC_INGRESADOR_TOTP_SECRET'
        'POC_TRAMITADOR_TOTP_SECRET'
    )
    $cryptoNames = @('POC_KEK_V1')

    foreach ($name in $dbNames) {
        $legacy = Join-Path $root $name
        $target = Join-Path $bd $name
        if ((Test-Path -LiteralPath $legacy -PathType Leaf) -and -not (Test-Path -LiteralPath $target -PathType Leaf)) {
            Move-Item -LiteralPath $legacy -Destination $target
        }
    }
    foreach ($name in $sistemaNames) {
        $legacy = Join-Path $root $name
        $target = Join-Path $sistema $name
        if ((Test-Path -LiteralPath $legacy -PathType Leaf) -and -not (Test-Path -LiteralPath $target -PathType Leaf)) {
            Move-Item -LiteralPath $legacy -Destination $target
        }
    }
    foreach ($name in $cryptoNames) {
        $legacy = Join-Path $root $name
        $target = Join-Path $crypto $name
        if ((Test-Path -LiteralPath $legacy -PathType Leaf) -and -not (Test-Path -LiteralPath $target -PathType Leaf)) {
            Move-Item -LiteralPath $legacy -Destination $target
        }
    }

    [pscustomobject]@{
        Root    = $root
        Bd      = $bd
        Sistema = $sistema
        Crypto  = $crypto
        DbNames = $dbNames
        SistemaNames = $sistemaNames
        CryptoNames  = $cryptoNames
    }
}

function Get-UnijudSecretPath {
    param(
        [Parameter(Mandatory)]
        [string]$Name,
        $Layout
    )
    if ($Layout.DbNames -contains $Name) {
        return Join-Path $Layout.Bd $Name
    }
    if ($Layout.SistemaNames -contains $Name) {
        return Join-Path $Layout.Sistema $Name
    }
    if ($Layout.CryptoNames -contains $Name) {
        return Join-Path $Layout.Crypto $Name
    }
    throw "Secreto desconocido o categoría incorrecta: $Name"
}

function Test-UnijudSecretCategory {
    param(
        [string]$Name,
        [ValidateSet('bd', 'sistema', 'crypto')]
        [string]$ExpectedCategory,
        $Layout
    )
    switch ($ExpectedCategory) {
        'bd' { return $Layout.DbNames -contains $Name }
        'sistema' { return $Layout.SistemaNames -contains $Name }
        'crypto' { return $Layout.CryptoNames -contains $Name }
    }
    return $false
}