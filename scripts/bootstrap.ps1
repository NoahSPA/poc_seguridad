#Requires -Version 7.4
[CmdletBinding()]
param([switch]$PassThru, [switch]$NodeOnly)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

if (-not $IsWindows -or [System.Runtime.InteropServices.RuntimeInformation]::OSArchitecture -ne 'X64') {
    throw 'El bootstrap requiere Windows x64 y PowerShell 7.4 o superior.'
}

$projectRoot = Split-Path -Parent $PSScriptRoot
$toolRoot = (New-Item -ItemType Directory -Force -Path (Join-Path $projectRoot '.tools')).FullName

function Install-ToolArchive {
    param([string]$Name, [string]$Directory, [uri]$Url, [string]$Algorithm, [string]$Hash)

    $destination = Join-Path $toolRoot $Directory
    if (Test-Path -LiteralPath $destination -PathType Container) {
        return $destination
    }

    $stageName = '.download-' + [guid]::NewGuid().ToString('N')
    $stage = (New-Item -ItemType Directory -Path (Join-Path $toolRoot $stageName)).FullName
    try {
        $archive = Join-Path $stage 'tool.zip'
        Write-Host "Descargando $Name desde $($Url.Host)"
        Invoke-WebRequest -Uri $Url -OutFile $archive -TimeoutSec 300
        if ((Get-FileHash -LiteralPath $archive -Algorithm $Algorithm).Hash -ne $Hash) {
            throw "La suma de verificación de $Name no coincide."
        }

        [IO.Compression.ZipFile]::ExtractToDirectory($archive, $stage)
        $extracted = (Resolve-Path -LiteralPath (Join-Path $stage $Directory)).ProviderPath
        if ((Split-Path -Parent $extracted) -ne $stage -or (Split-Path -Parent $destination) -ne $toolRoot) {
            throw "La ruta de extracción de $Name está fuera del directorio previsto."
        }
        try {
            [IO.Directory]::Move($extracted, $destination)
        } catch [IO.IOException] {
            if (-not (Test-Path -LiteralPath $destination -PathType Container)) { throw }
        }
        return $destination
    } finally {
        $resolvedStage = (Resolve-Path -LiteralPath $stage).ProviderPath
        if ((Split-Path -Parent $resolvedStage) -eq $toolRoot -and (Split-Path -Leaf $resolvedStage) -eq $stageName) {
            Remove-Item -LiteralPath $resolvedStage -Recurse -Force
        }
    }
}

$nodeRoot = Install-ToolArchive -Name 'Node.js 24.24.0' -Directory 'node-v24.24.0-win-x64' `
    -Url 'https://nodejs.org/dist/v24.24.0/node-v24.24.0-win-x64.zip' -Algorithm SHA256 `
    -Hash '97cde0e6f2bfc44422cdb37ea507ca06f257b8bd70852ee532d44684e46561fc'
if ($NodeOnly) {
    if ($PassThru) { [pscustomobject]@{ Node = $nodeRoot; Cache = (Join-Path $toolRoot 'cache') } }
    return
}
$javaRoot = Install-ToolArchive -Name 'Temurin 25.0.5.1+2' -Directory 'jdk-25.0.5.1+2' `
    -Url 'https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/OpenJDK25U-jdk_x64_windows_hotspot_25.0.5.1_2.zip' -Algorithm SHA256 `
    -Hash '849d380ab0a64d9098e7d3a2de28beb73841c3b255c8284f019ccd8748c5eb5b'
$mavenRoot = Install-ToolArchive -Name 'Apache Maven 3.10.3' -Directory 'apache-maven-3.10.3' `
    -Url 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.10.3/apache-maven-3.10.3-bin.zip' -Algorithm SHA512 `
    -Hash '008350813d96c3c8acfb9aab794f4ee6604d6834a48b313201a4dbd37836b65b1a116dd1f70a6352155fd9cde0296574beb00ee74e9d3484ecd233932d298fe9'

if ($PassThru) {
    [pscustomobject]@{ Node = $nodeRoot; Java = $javaRoot; Maven = $mavenRoot; Cache = (Join-Path $toolRoot 'cache') }
} else {
    Write-Host 'Herramientas preparadas en .tools.'
}
