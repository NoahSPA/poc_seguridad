#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('Backend','Frontend','Observatory')][string]$Component,
    [switch]$SkipBuild
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = Split-Path -Parent $PSScriptRoot
$log = Join-Path $root ".poc/runtime/$Component-$PID.log"
Start-Transcript -LiteralPath $log | Out-Null
$env:POC_READY_FILE = $null
$Host.UI.RawUI.WindowTitle = switch ($Component) {
    Backend { 'UNIJUD — Backend' }
    Frontend { 'UNIJUD — Frontend' }
    Observatory { 'UNIJUD — Security Observatory' }
}
if ($Component -eq 'Backend') {
    Set-Location -LiteralPath (Join-Path $root 'backend')
    $env:POC_READY_FILE = Join-Path $root ".poc/runtime/Backend-$PID.ready"
    $env:POC_AUDIT_VERIFY_ON_STARTUP = 'true'
    Remove-Item -LiteralPath $env:POC_READY_FILE -ErrorAction SilentlyContinue
    $login = ConvertTo-SecureString $env:POC_LOGIN_PASSWORD -AsPlainText -Force
    try {
        & (Join-Path $PSScriptRoot 'start.ps1') -LoginPassword $login -SkipBuild:$SkipBuild -ManagedRuntime
    } finally {
        Remove-Item -LiteralPath $env:POC_READY_FILE -ErrorAction SilentlyContinue
    }
    return
}

Set-Location -LiteralPath (Join-Path $root $Component.ToLowerInvariant())
$tools = & (Join-Path $PSScriptRoot 'bootstrap.ps1') -NodeOnly -PassThru
$node = Join-Path $tools.Node 'node.exe'
$npm = Join-Path $tools.Node 'node_modules/npm/bin/npm-cli.js'
if (!$SkipBuild) {
    & $node $npm ci --ignore-scripts --no-audit --no-fund --cache (Join-Path $tools.Cache 'npm')
}
if ($Component -eq 'Frontend') {
    $port = $env:UNIJUD_FRONTEND_PORT ?? '4200'
    $env:UNIJUD_BACKEND_URL ??= "https://127.0.0.1:$($env:SERVER_PORT ?? '8443')"
    & $node scripts/start.mjs --port $port
} else {
    if (!$SkipBuild) { & $node scripts/build.mjs }
    & $node scripts/serve.mjs
}
