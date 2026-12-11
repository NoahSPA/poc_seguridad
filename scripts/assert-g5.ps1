#Requires -Version 7.4
[CmdletBinding()]
param([Parameter(Mandatory)][string]$Reports)

$ErrorActionPreference = 'Stop'
function ReadReport([string]$Name) {
    Get-Content -LiteralPath (Join-Path $Reports $Name) -Raw | ConvertFrom-Json
}

$secrets = ReadReport 'source/gitleaks.json'
$history = if (Test-Path -LiteralPath (Join-Path $Reports 'history.json')) { ReadReport 'history.json' }
$sast = ReadReport 'source/semgrep.json'
$osv = ReadReport 'dependencies/osv-results.json'
$image = ReadReport 'image/summary.json'
$pluginBom = ReadReport 'dependencies/backend-build-plugins.cdx.json'
$distributionBom = ReadReport 'dependencies/maven-distribution.cdx.json'
$runtimeBom = ReadReport 'dependencies/backend-runtime.cdx.json'
$failures = [Collections.Generic.List[string]]::new()
if ($secrets.positiveControl.exitCode -ne 1 -or $secrets.scan.exitCode -ne 0 -or
    $secrets.artifact.scan.exitCode -ne 0 -or $secrets.files -lt 1) {
    $failures.Add('Gitleaks: control positivo inválido o hallazgos en archivos/JAR.')
}
$runtimeHash = ($runtimeBom.metadata.component.hashes | Where-Object alg -CEQ 'SHA-256').content
if (-not $runtimeHash -or $runtimeHash -cne $secrets.artifact.sha256) {
    $failures.Add('El SBOM de ejecución y Gitleaks deben referirse al mismo JAR.')
}
if (-not $history -or $history.exitCode -ne 0 -or -not $history.revision) {
    $failures.Add('Gitleaks: hallazgos históricos o evidencia incompleta.')
}
if ($sast.paths.Count -lt 1) { $failures.Add('Semgrep: sin archivos analizados.') }
$reviewedPath = 'backend/src/main/java/cl/unijud/poc/cryptography/ReservedDocumentStore.java'
$reviewedText = (Get-Content -LiteralPath (Join-Path (Split-Path -Parent $PSScriptRoot) $reviewedPath) -Raw).
    Replace(([string][char]13 + [char]10), [string][char]10)
$reviewedHash = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($reviewedText)))
foreach ($finding in $sast.findings) {
    $reviewed = $finding.rule -eq 'scripts.unijud.java.string-built-sql' -and
        $finding.file -eq $reviewedPath -and $finding.line -in 26, 49 -and
        $reviewedHash -eq '7132B350F56615D62988C1BF903C230434EEF3AEE83F994539B347AA3F8A68FE'
    if (-not $reviewed) { $failures.Add("Semgrep: $($finding.rule) requiere revisión.") }
}
if ($osv.queried -lt 1 -or $osv.positiveControl.advisories.Count -lt 1 -or
    $pluginBom.components.Count -lt 1 -or $distributionBom.components.Count -lt 1) {
    $failures.Add('SCA: inventario de plugins o de la distribución Maven, o comprobación OSV, incompletos.')
}
$pending = @($osv.advisories | Where-Object { -not $_.withdrawn -and $_.level -notin 'LOW','MODERATE','MEDIUM' })
if ($pending.Count -gt 0) {
    $failures.Add("OSV: avisos activos altos, críticos o pendientes de clasificar: $($pending.id -join ', ').")
}
if (-not $image.database.Version -or $image.components -lt 1 -or $image.blocking -ne 0) {
    $failures.Add("Trivy: análisis incompleto o $($image.blocking) avisos altos/críticos en el sistema operativo.")
}
if ($failures.Count -gt 0) { throw ($failures -join [Environment]::NewLine) }
Write-Host 'G5 aprobado para los informes suministrados.'
