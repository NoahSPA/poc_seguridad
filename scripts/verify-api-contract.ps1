#Requires -Version 7.4
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$java = Join-Path $root '.tools\jdk-25.0.5.1+2'
$maven = Join-Path $root '.tools\apache-maven-3.10.3\bin\mvn.cmd'
if (-not (Test-Path -LiteralPath $maven)) { throw "No está el Maven local en $maven" }
$env:JAVA_HOME = $java
$env:Path = "$java\bin;" + $env:Path
$out = Join-Path $root 'evidence\api-security'
New-Item -ItemType Directory -Force -Path $out | Out-Null
$started = [DateTime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ')
Push-Location $root
try {
    $gitHead = (& git rev-parse HEAD).Trim()
    $gitStatus = (& git status --short | Out-String).Trim()
    & $maven -B -ntp -f backend/pom.xml "-Dtest=ApiRouteNormalizerTest,ApiContractComparatorTest,ApiContractDiscoveryTest" "-Dunijud.api.contract.fail=true" test
    $code = $LASTEXITCODE
} finally {
    Pop-Location
}
$reportPath = Join-Path $out 'contract-report.json'
$report = if (Test-Path $reportPath) { Get-Content -Raw $reportPath | ConvertFrom-Json } else { $null }
$meta = [ordered]@{
    utc = $started
    os = [Environment]::OSVersion.VersionString
    java = (& java -version 2>&1 | Out-String).Trim()
    maven = '3.10.3'
    springBoot = '4.0.10'
    node = 'no aplica en este comando'
    gitHead = $gitHead
    gitStatus = $gitStatus
    command = 'pwsh -NoProfile -ExecutionPolicy Bypass -File scripts/verify-api-contract.ps1'
    exitCode = $code
    openApi = $report.openApi
    runtime = $report.runtime
    approved = $report.approved
    error = $report.error
    warning = $report.warning
    info = $report.info
    pendiente = $report.pendiente
    bloqueado = $report.bloqueado
    reports = @('evidence/api-security/openapi.json','evidence/api-security/runtime.json','evidence/api-security/contract-report.json','evidence/api-security/run.json')
}
$meta | ConvertTo-Json -Depth 5 | Set-Content -Encoding utf8NoBOM (Join-Path $out 'run.json')
Write-Output "openApi=$($report.openApi) runtime=$($report.runtime) approved=$($report.approved) error=$($report.error) exit=$code"
exit $code
