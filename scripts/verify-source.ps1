#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$GitleaksImage,
    [Parameter(Mandatory)][string]$SemgrepImage,
    [string]$Results = 'backend/target/g5-source',
    [string]$JarPath
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$root = Split-Path -Parent $PSScriptRoot
$Results = [IO.Path]::GetFullPath($Results)
if (Test-Path -LiteralPath $Results) { throw 'Usa un directorio nuevo para esta ejecución.' }
foreach ($ref in $GitleaksImage, $SemgrepImage) {
    if ($ref -cnotmatch '@sha256:[0-9a-f]{64}$') { throw 'Usa imágenes locales fijadas por digest.' }
}
$stage = Join-Path $root ".poc/g5-source-$([guid]::NewGuid())"
$source = Join-Path $stage 'source'
$canary = Join-Path $stage 'canary'
$artifact = Join-Path $stage 'artifact'
$jar = if ($JarPath) { [IO.Path]::GetFullPath($JarPath) } else { Join-Path $root 'backend/target/unijud-poc-0.1.0-SNAPSHOT.jar' }
if (-not (Test-Path -LiteralPath $jar -PathType Leaf)) { throw 'Ejecuta scripts/start.ps1 -BuildOnly primero.' }
New-Item -ItemType Directory -Path $source, $canary, $artifact, $Results | Out-Null
$excludedDirectories = @('.git', '.tools', '.poc', 'node_modules', 'target', 'dist', '.angular', '.cache', 'history', 'export', 'g5')
function Get-SourceFiles([string]$Directory) {
    foreach ($entry in Get-ChildItem -LiteralPath $Directory -Force) {
        if ($entry.Attributes -band [IO.FileAttributes]::ReparsePoint) { continue }
        if ($entry.PSIsContainer) {
            if ($entry.Name -notin $excludedDirectories) { Get-SourceFiles $entry.FullName }
        } else {
            [IO.Path]::GetRelativePath($root, $entry.FullName).Replace('\', '/')
        }
    }
}

Push-Location -LiteralPath $root
try {
    $files = @(Get-SourceFiles $root)
    if ($files.Count -eq 0) { throw 'Inventario de archivos vacío.' }
    $manifest = foreach ($file in ($files | Sort-Object)) {
        $target = Join-Path $source $file
        New-Item -ItemType Directory -Force -Path (Split-Path -Parent $target) | Out-Null
        Copy-Item -LiteralPath $file -Destination $target
        "$((Get-FileHash -LiteralPath $target).Hash.ToLowerInvariant())  $file"
    }
    $files | Sort-Object | Set-Content -LiteralPath (Join-Path $Results 'source-files.txt')
    $manifest | Set-Content -LiteralPath (Join-Path $Results 'source-files.sha256') -Encoding utf8

    $testKey = [Security.Cryptography.RSA]::Create(2048)
    try {
        $testKey.ExportPkcs8PrivateKeyPem() | Set-Content -LiteralPath (Join-Path $canary 'synthetic.pem')
    } finally { $testKey.Dispose() }

    function RunGitleaks([string]$Folder, [int]$ArchiveDepth = 0) {
        $dockerArgs = @('run','--pull','never','--rm','--network','none','--read-only','--cap-drop','ALL',
            '--mount',"type=bind,source=$Folder,target=/scan,readonly",$GitleaksImage,'dir','/scan',
            '--no-banner','--log-level','error','--redact=100','--max-archive-depth',"$ArchiveDepth",
            '--report-format','json','--report-path=-')
        $raw = & docker @dockerArgs
        $status = $LASTEXITCODE
        if ($status -notin 0, 1 -or -not $raw) { throw "Gitleaks no terminó el análisis. Código $status." }
        $report = ($raw -join "`n") | ConvertFrom-Json
        $locations = @($report | Where-Object { $_ } | ForEach-Object {
            @{rule=$_.RuleID; file=($_.File -replace '^/scan/', ''); line=$_.StartLine}
        })
        if ($status -eq 1 -and $locations.Count -eq 0) { throw 'Gitleaks devolvió un código de hallazgo sin evidencia.' }
        @{exitCode=$status; findings=$locations}
    }

    $positive = RunGitleaks $canary
    if ($positive.exitCode -ne 1 -or 'private-key' -notin $positive.findings.rule) {
        throw "Falló el control positivo de Gitleaks. Código $($positive.exitCode), coincidencias $($positive.findings.Count)."
    }
    $scan = RunGitleaks $source
    Copy-Item -LiteralPath $jar -Destination $artifact
    $archiveScan = RunGitleaks $artifact 1
    @{image=$GitleaksImage; utc=[DateTime]::UtcNow.ToString('o'); files=$files.Count;
        sourceManifestSha256=(Get-FileHash -LiteralPath (Join-Path $Results 'source-files.sha256')).Hash.ToLowerInvariant();
        positiveControl=$positive; scan=$scan;
        artifact=@{sha256=(Get-FileHash -LiteralPath $jar).Hash.ToLowerInvariant(); scan=$archiveScan}} | ConvertTo-Json -Depth 10 |
        Set-Content -LiteralPath (Join-Path $Results 'gitleaks.json')

    $semgrepArgs = @('run','--pull','never','--rm','--network','none','--cap-drop','ALL','--tmpfs','/tmp',
        '--mount',"type=bind,source=$source,target=/src,readonly",'--workdir','/src','--entrypoint','semgrep',$SemgrepImage,
        'scan','--config','scripts/g5-semgrep.yml','--metrics=off','--disable-version-check','--no-git-ignore','--json','--quiet',
        'backend/src/main','frontend/src','observatory/src','observatory/scripts')
    $json = & docker @semgrepArgs
    if ($LASTEXITCODE -ne 0) { throw "Semgrep no terminó el análisis. Código $LASTEXITCODE." }
    $report = ($json -join [Environment]::NewLine) | ConvertFrom-Json
    if (@($report.errors | Where-Object { $_ }).Count -gt 0) { throw 'Semgrep reportó errores de análisis.' }
    $findings = @($report.results | ForEach-Object {
        @{rule=$_.check_id; file=$_.path; line=$_.start.line; severity=$_.extra.severity}
    })
    @{image=$SemgrepImage; version=$report.version; utc=[DateTime]::UtcNow.ToString('o');
        paths=@($report.paths.scanned); findings=$findings} | ConvertTo-Json -Depth 10 |
        Set-Content -LiteralPath (Join-Path $Results 'semgrep.json')
    Write-Host "Gitleaks fuente: $($scan.findings.Count), JAR: $($archiveScan.findings.Count). Semgrep: $($findings.Count). Resultados: $Results"
} finally {
    Pop-Location
    $resolvedStage = (Resolve-Path -LiteralPath $stage).Path
    $pocRoot = (Resolve-Path -LiteralPath (Join-Path $root '.poc')).Path
    if ((Split-Path -Parent $resolvedStage) -ceq $pocRoot -and (Split-Path -Leaf $resolvedStage) -like 'g5-source-*') {
        Remove-Item -LiteralPath $resolvedStage -Recurse -Force
    }
}
