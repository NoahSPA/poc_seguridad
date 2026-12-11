#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$GitleaksImage,
    [string]$Repository = '.',
    [string]$Report = 'backend/target/g5-history.json'
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
if ($GitleaksImage -cnotmatch '@sha256:[0-9a-f]{64}$') { throw 'Fija Gitleaks por digest.' }
$repo = (Resolve-Path -LiteralPath $Repository).Path
$gitRoot = & git -C $repo rev-parse --show-toplevel 2>$null
if ($LASTEXITCODE -ne 0 -or (Resolve-Path -LiteralPath $gitRoot).Path -ne $repo) {
    throw 'El historial requiere un clon Git autorizado.'
}
$shallow = & git -C $repo rev-parse --is-shallow-repository
if ($LASTEXITCODE -ne 0 -or $shallow -cne 'false') { throw 'El historial requiere un clon sin profundidad limitada.' }
$revision = & git -C $repo rev-parse HEAD
if ($LASTEXITCODE -ne 0) { throw 'No se pudo identificar HEAD.' }
$refCount = @(& git -C $repo for-each-ref '--format=%(refname)').Count
if ($LASTEXITCODE -ne 0) { throw 'No se pudieron contar las referencias locales.' }
$Report = [IO.Path]::GetFullPath($Report)
if (Test-Path -LiteralPath $Report) { throw 'Usa una ruta de reporte nueva.' }
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $Report) | Out-Null
$raw = New-TemporaryFile
try {
    $run = @('run','--pull','never','--rm','--network','none','--read-only','--cap-drop','ALL',
        '--env','GIT_CONFIG_COUNT=1','--env','GIT_CONFIG_KEY_0=safe.directory','--env','GIT_CONFIG_VALUE_0=/scan',
        '--mount',"type=bind,source=$repo,target=/scan,readonly",
        '--mount',"type=bind,source=$($raw.FullName),target=/report.json",
        $GitleaksImage,'git','/scan','--log-opts=--all HEAD','--no-banner','--log-level','error',
        '--redact=100','--report-format','json','--report-path','/report.json')
    & docker @run | Out-Null
    $status = $LASTEXITCODE
    if ($status -notin 0, 1 -or $raw.Length -eq 0 -and (Get-Item -LiteralPath $raw.FullName).Length -eq 0) {
        throw "No se completó el análisis histórico. Código $status."
    }
    $findings = @(Get-Content -LiteralPath $raw.FullName -Raw | ConvertFrom-Json | Where-Object { $_ } | ForEach-Object {
        @{rule=$_.RuleID; file=$_.File; line=$_.StartLine; commit=$_.Commit}
    })
    if ($status -eq 1 -and $findings.Count -eq 0) { throw 'Gitleaks devolvió un código de hallazgo sin evidencia.' }
    @{utc=[DateTime]::UtcNow.ToString('o'); image=$GitleaksImage; revision=$revision;
        references=$refCount; exitCode=$status; findings=$findings} |
        ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $Report
} finally {
    Remove-Item -LiteralPath $raw.FullName
}
