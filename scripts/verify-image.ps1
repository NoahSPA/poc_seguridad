#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Image,
    [Parameter(Mandatory)][string]$TrivyImage,
    [string]$Results = 'backend/target/g5-image'
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
if ($TrivyImage -cnotmatch '@sha256:[0-9a-f]{64}$') { throw 'Fija Trivy por digest.' }
$Results = [IO.Path]::GetFullPath($Results)
if (Test-Path -LiteralPath $Results) { throw 'Usa un directorio de resultados nuevo.' }
$root = Split-Path -Parent $PSScriptRoot
$temp = Join-Path $root ".poc/g5-image-$([guid]::NewGuid())"
$cache = Join-Path $temp 'cache'
New-Item -ItemType Directory -Path $cache, $Results | Out-Null
try {
    $inspected = @((docker image inspect $Image | ConvertFrom-Json))[0]
    $imageId = $inspected.Id
    if (-not $imageId) { throw 'No se pudo identificar la imagen local.' }
    $archive = Join-Path $temp 'image.tar'
    docker image save --output $archive $imageId
    $cacheMount = "type=bind,source=$cache,target=/cache"
    $containerUser = @()
    if ($IsLinux) {
        $uid = id -u
        $gid = id -g
        $containerUser = @('--user', "${uid}:${gid}")
    }
    docker run --pull never --rm --cap-drop ALL @containerUser --mount $cacheMount $TrivyImage image --cache-dir /cache --download-db-only
    $base = @('run','--pull','never','--rm','--network','none','--cap-drop','ALL',
        $containerUser
        '--mount',"type=bind,source=$temp,target=/input,readonly",
        '--mount',$cacheMount,'--mount',"type=bind,source=$Results,target=/result",
        $TrivyImage,'image','--cache-dir','/cache','--input','/input/image.tar',
        '--offline-scan','--skip-db-update','--skip-java-db-update','--scanners','vuln','--pkg-types','os')
    docker @base --format json --output /result/trivy-os.json
    docker @base --format cyclonedx --output /result/image-os.cdx.json
    $db = Get-Content -LiteralPath (Join-Path $cache 'db/metadata.json') -Raw | ConvertFrom-Json
    $report = Get-Content -LiteralPath (Join-Path $Results 'trivy-os.json') -Raw | ConvertFrom-Json
    $sbom = Get-Content -LiteralPath (Join-Path $Results 'image-os.cdx.json') -Raw | ConvertFrom-Json
    if (-not $report.Metadata.OS.Family -or @($sbom.components).Count -eq 0) {
        throw 'Trivy no identificó el sistema operativo o su inventario.'
    }
    $high = @($report.Results.Vulnerabilities | Where-Object Severity -In 'HIGH','CRITICAL')
    @{
        utc = [DateTime]::UtcNow.ToString('o')
        image = $Image; imageId = $imageId; repoDigests = @($inspected.RepoDigests)
        platform = "$($inspected.Os)/$($inspected.Architecture)"; user = $inspected.Config.User
        scanner = $TrivyImage; database = $db; os = $report.Metadata.OS
        components = @($sbom.components).Count
        counts = @($report.Results.Vulnerabilities | Group-Object Severity | ForEach-Object { @{severity=$_.Name; count=$_.Count} })
        blocking = $high.Count
    } | ConvertTo-Json -Depth 12 | Set-Content -LiteralPath (Join-Path $Results 'summary.json')
    Write-Host "Imagen $imageId. Avisos altos o críticos: $($high.Count)."
} finally {
    $resolvedTemp = (Resolve-Path -LiteralPath $temp).Path
    $pocRoot = (Resolve-Path -LiteralPath (Join-Path $root '.poc')).Path
    if ((Split-Path -Parent $resolvedTemp) -ceq $pocRoot -and (Split-Path -Leaf $resolvedTemp) -like 'g5-image-*') {
        Remove-Item -LiteralPath $resolvedTemp -Recurse -Force
    }
}
