#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Reports,
    [Parameter(Mandatory)][string]$Image,
    [Parameter(Mandatory)][string]$VerifyLog,
    [Parameter(Mandatory)][string]$ResolutionLog,
    [Parameter(Mandatory)][string]$ImageBuildLog
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = Split-Path -Parent $PSScriptRoot
$policy = Get-Content -LiteralPath "$PSScriptRoot/g5-scope-policy.json" -Raw | ConvertFrom-Json -AsHashtable

function FileHash([string]$Path) {
    (Get-FileHash -LiteralPath $Path).Hash.ToLowerInvariant()
}

function MavenTrace([string]$Log) {
    $lines = Get-Content -LiteralPath $Log
    $goals = @(foreach ($line in $lines) {
        if ($line -match '\[INFO\] --- ([\w.-]+:[\w.-]+:[\w.-]+) \([^)]+\) @ unijud-poc ---$') { $Matches[1] }
    })
    $realms = @(foreach ($line in $lines) {
        if ($line -match '\[DEBUG\] Created new class realm ((?:plugin|extension)>[\w.:-]+)$') { $Matches[1] }
    })
    $included = @(foreach ($line in $lines) {
        if ($line -match '\[DEBUG\]\s+Included:\s+([\w.+-]+:[\w.+-]+):') { $Matches[1] }
    })
    $complete = $goals.Count -gt 0 -and $realms.Count -gt 0 -and $included.Count -gt 0 -and
        [bool]($lines -match '\[INFO\] BUILD SUCCESS\s*$')
    @{
        complete=$complete; sha256=(FileHash $Log); goals=$goals
        realms=@($realms | Sort-Object -Unique); included=@($included | Sort-Object -Unique)
    }
}

$traces = @{
    verify=(MavenTrace $VerifyLog)
    resolution=(MavenTrace $ResolutionLog)
    imageBuild=(MavenTrace $ImageBuildLog)
}
$recipes = [ordered]@{}
foreach ($file in $policy.reviewedFiles.Keys) {
    # Normalizar CRLF para verificar el mismo flujo en Windows y Linux.
    $content = (Get-Content -LiteralPath (Join-Path $root $file) -Raw).Replace("`r`n", "`n")
    $recipes[$file] = [Convert]::ToHexString(
        [Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($content))).ToLowerInvariant()
}
$recipeReviewed = @($policy.reviewedFiles.Keys | Where-Object {
    $recipes[$_] -cne $policy.reviewedFiles[$_]
}).Count -eq 0
$repoOverrides = (Test-Path -LiteralPath (Join-Path $root '.mvn')) -or
    (Test-Path -LiteralPath (Join-Path $root 'backend/.mvn'))

$artifact = @((docker image inspect $Image | ConvertFrom-Json))[0]
if ($artifact.Id -cnotmatch '^sha256:[0-9a-f]{64}$') { throw 'No se pudo identificar la imagen final.' }
$temp = Join-Path (Join-Path $root '.poc') "g5-scope-image-$([guid]::NewGuid())"
New-Item -ItemType Directory -Path $temp -Force | Out-Null
$container = $null
try {
    $container = docker create --network none --read-only $artifact.Id
    $filesystem = Join-Path $temp 'rootfs.tar'
    $jar = Join-Path $temp 'app.jar'
    docker export --output $filesystem $container
    docker cp "${container}:/app/app.jar" $jar
    $paths = @(tar -tf $filesystem)
    $auxiliaryPaths = @($paths -match '(^|/)(mvn|mvnw|\.m2|maven|jetty|guava)([/.-]|$)')
    $archive = [IO.Compression.ZipFile]::OpenRead($jar)
    try {
        $embedded = @($archive.Entries.FullName -match '(?i)(?:^|/)(?:jetty[-/]|guava[-/]|com/google/common/)')
    } finally { $archive.Dispose() }
    $runtime = @{
        imageId=$artifact.Id; jarSha256=(FileHash $jar); user=$artifact.Config.User
        entrypoint=@($artifact.Config.Entrypoint); files=$paths.Count
        auxiliaryPaths=$auxiliaryPaths; jarAuxiliaryEntries=$embedded
    }
} finally {
    if ($container) { docker rm $container | Out-Null }
    foreach ($name in 'rootfs.tar', 'app.jar') {
        $path = Join-Path $temp $name
        if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path -Force }
    }
    Remove-Item -LiteralPath $temp
}

$hashes = [ordered]@{}
foreach ($file in 'dependencies/backend-runtime.cdx.json','dependencies/backend-test.cdx.json',
    'dependencies/backend-build-plugins.cdx.json','dependencies/maven-distribution.cdx.json',
    'dependencies/maven-resolution.txt','source/gitleaks.json','image/summary.json','image/trivy-os.json') {
    $hashes[$file] = FileHash (Join-Path $Reports $file)
}
[ordered]@{
    schema=1; utc=[DateTime]::UtcNow.ToString('o'); recipes=$recipes; recipeReviewed=$recipeReviewed
    repositoryMavenOverrides=$repoOverrides; runtime=$runtime; traces=$traces; reportHashes=$hashes
} | ConvertTo-Json -Depth 14 | Set-Content -LiteralPath (Join-Path $Reports 'scope.json') -Encoding utf8
