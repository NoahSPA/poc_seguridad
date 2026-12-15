#Requires -Version 7.4
[CmdletBinding()]
param([Parameter(Mandatory)][string]$Reports)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
function ReadReport([string]$Name) {
    Get-Content -LiteralPath (Join-Path $Reports $Name) -Raw | ConvertFrom-Json
}

$secrets = ReadReport 'source/gitleaks.json'
$history = if (Test-Path -LiteralPath (Join-Path $Reports 'history.json')) { ReadReport 'history.json' }
$sast = ReadReport 'source/semgrep.json'
$osv = ReadReport 'dependencies/osv-results.json'
$osvInput = ReadReport 'dependencies/osv-input.json'
$image = ReadReport 'image/summary.json'
$trivy = ReadReport 'image/trivy-os.json'
$pluginBom = ReadReport 'dependencies/backend-build-plugins.cdx.json'
$distributionBom = ReadReport 'dependencies/maven-distribution.cdx.json'
$runtimeBom = ReadReport 'dependencies/backend-runtime.cdx.json'
$testBom = ReadReport 'dependencies/backend-test.cdx.json'
$scope = if (Test-Path -LiteralPath (Join-Path $Reports 'scope.json')) { ReadReport 'scope.json' }
$policy = Get-Content -LiteralPath "$PSScriptRoot/g5-scope-policy.json" -Raw | ConvertFrom-Json -AsHashtable
$failures = [Collections.Generic.List[string]]::new()
$blocking = [Collections.Generic.List[object]]::new()
$auxiliary = [Collections.Generic.List[object]]::new()
$residual = [Collections.Generic.List[object]]::new()
$pending = [Collections.Generic.List[object]]::new()
$reviewedFindings = [Collections.Generic.List[object]]::new()
$manifest = Join-Path $Reports 'source/source-files.sha256'
if ($secrets.positiveControl.exitCode -ne 1 -or $secrets.scan.exitCode -ne 0 -or
    $secrets.artifact.scan.exitCode -ne 0 -or $secrets.files -lt 1 -or
    -not (Test-Path -LiteralPath $manifest) -or
    $secrets.sourceManifestSha256 -cne (Get-FileHash -LiteralPath $manifest).Hash.ToLowerInvariant()) {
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
$reviewedText = (Get-Content -LiteralPath (Join-Path $root $reviewedPath) -Raw).
    Replace(([string][char]13 + [char]10), [string][char]10)
$reviewedHash = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($reviewedText)))
foreach ($finding in $sast.findings) {
    $reviewed = $finding.rule -eq 'scripts.unijud.java.string-built-sql' -and
        $finding.file -eq $reviewedPath -and $finding.line -in 26, 49 -and
        $reviewedHash -eq '7132B350F56615D62988C1BF903C230434EEF3AEE83F994539B347AA3F8A68FE'
    if ($reviewed) {
        $reviewedFindings.Add($finding)
    } else {
        $pending.Add(@{source='Semgrep'; id=$finding.rule; component=$finding.file;
            line=$finding.line; domain='aplicacion'; severity=$finding.severity; reason='Revisión de código pendiente.'})
    }
}
if ($osv.queried -lt 1 -or $osv.queried -ne $osvInput.queries.Count -or
    $osv.positiveControl.advisories.Count -lt 1 -or -not $osv.PSObject.Properties['matches'] -or
    -not $osv.PSObject.Properties['advisories'] -or $pluginBom.components.Count -lt 1 -or
    $distributionBom.components.Count -lt 1 -or $testBom.components.Count -lt 1 -or $runtimeBom.components.Count -lt 1) {
    $failures.Add('SCA: inventario de plugins o de la distribución Maven, o comprobación OSV, incompletos.')
}

$scopeReportFiles = @(
    'dependencies/backend-runtime.cdx.json', 'dependencies/backend-test.cdx.json',
    'dependencies/backend-build-plugins.cdx.json', 'dependencies/maven-distribution.cdx.json',
    'dependencies/maven-resolution.txt', 'source/gitleaks.json', 'image/summary.json', 'image/trivy-os.json'
)
$bound = $scope.schema -eq 1 -and $scope.runtime.imageId -ceq $image.imageId -and
    $scope.runtime.imageId -cmatch '^sha256:[0-9a-f]{64}$' -and
    $scope.runtime.jarSha256 -ceq $runtimeHash -and $scope.runtime.files -gt 0 -and
    $scope.runtime.user -ceq '10001:10001' -and ($scope.runtime.entrypoint -join ' ') -ceq '/bin/sh /app/entrypoint.sh' -and
    @($scopeReportFiles | Where-Object {
        $actual = (Get-FileHash -LiteralPath (Join-Path $Reports $_)).Hash.ToLowerInvariant()
        $scope.reportHashes.$_ -cne $actual
    }).Count -eq 0
if (-not $bound) { $failures.Add('Alcance: falta evidencia vinculada al JAR, a la imagen final o a los inventarios.') }

$recipesCurrent = @($policy.reviewedFiles.Keys | Where-Object {
    $recipe = (Get-Content -LiteralPath (Join-Path $root $_) -Raw).Replace("`r`n", "`n")
    $actual = [Convert]::ToHexString(
        [Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($recipe))).ToLowerInvariant()
    $scope.recipes.$_ -cne $actual -or $policy.reviewedFiles[$_] -cne $actual
}).Count -eq 0
$traces = @($scope.traces.verify, $scope.traces.resolution, $scope.traces.imageBuild)
$executionComplete = @($traces | Where-Object { $_.complete -ne $true -or $_.sha256 -cnotmatch '^[0-9a-f]{64}$' }).Count -eq 0 -and
    ($scope.traces.verify.goals -join ' ') -ceq ($scope.traces.imageBuild.goals -join ' ') -and
    ($scope.traces.resolution.goals -join ' ') -ceq 'dependency:3.9.0:resolve-plugins'
if (-not $executionComplete) { $failures.Add('Alcance: falta la traza de ejecución del build, la resolución de plugins o el empaquetado Docker.') }
$siteOrJettyUsed = @($traces | ForEach-Object { $_.goals; $_.realms; $_.included } |
    Where-Object { $_ -match '^(?:site:|jetty:)|maven-site-plugin|org\.eclipse\.jetty(?:[.:]|$)' }).Count -gt 0
$runtimeHasAuxiliary = $scope.runtime.auxiliaryPaths.Count -gt 0 -or $scope.runtime.jarAuxiliaryEntries.Count -gt 0
$auxiliaryIsolated = $bound -and $executionComplete -and $recipesCurrent -and $scope.recipeReviewed -eq $true -and
    $scope.repositoryMavenOverrides -eq $false -and -not (Test-Path -LiteralPath "$root/.mvn") -and
    -not (Test-Path -LiteralPath "$root/backend/.mvn") -and -not $siteOrJettyUsed -and -not $runtimeHasAuxiliary

# La coordenada puede pertenecer a varios classpaths. La excepción exige un único plugin propietario.
$pluginOrigins = @{}
$owner = $null
foreach ($line in Get-Content -LiteralPath (Join-Path $Reports 'dependencies/maven-resolution.txt')) {
    if ($line -match '^ {3}(\S+):jar:(\S+)$') { $owner = $line.Trim(); continue }
    if ($line -match '^ {6}([\w.+-]+:[\w.+-]+):jar:(?:[\w.+-]+:)?([^:\s]+)$' -and $owner) {
        $key = "$($Matches[1])|$($Matches[2])"
        $pluginOrigins[$key] += @($owner)
    }
}
$domains = @{}
foreach ($inventory in @(
    @{domain='dependencias-runtime'; bom=$runtimeBom},
    @{domain='cadena-construccion'; bom=$testBom},
    @{domain='cadena-construccion'; bom=$distributionBom}
)) {
    foreach ($component in $inventory.bom.components) {
        $domains["$($component.group):$($component.name)|$($component.version)"] += @($inventory.domain)
    }
}
$pluginKeys = @{}
foreach ($component in $pluginBom.components) {
    $pluginKeys["$($component.group):$($component.name)|$($component.version)"] = $true
}
$queries = @{}
foreach ($query in $osvInput.queries) {
    $queries["$($query.package.ecosystem)|$($query.package.name)|$($query.version)"] = $true
}
$npmScopes = @{}
foreach ($project in 'frontend', 'observatory') {
    $lock = Get-Content -LiteralPath (Join-Path $root "$project/package-lock.json") -Raw | ConvertFrom-Json -AsHashtable
    foreach ($entry in $lock.packages.GetEnumerator()) {
        if (-not $entry.Key) { continue }
        $name = if ($entry.Value.name) { $entry.Value.name } else { $entry.Key -replace '^.*node_modules/', '' }
        $domain = if ($project -eq 'frontend' -and $entry.Value.dev -ne $true) { 'dependencias-runtime' } else { 'cadena-construccion' }
        $npmScopes["$name|$($entry.Value.version)"] += @($domain)
    }
}
$advisories = @{}
foreach ($record in $osv.advisories) {
    $advisories[$record.id] = $record
    if (-not $record.withdrawn -and $record.id -notin $osv.matches.advisory) {
        $pending.Add(@{source='OSV'; id=$record.id; severity=$record.level; reason='Aviso activo sin coordenada asociada.'})
    }
}
$high = @('HIGH','CRITICAL')
$lower = @('LOW','MODERATE','MEDIUM')
foreach ($match in $osv.matches) {
    $key = "$($match.package)|$($match.version)"
    $record = $advisories[$match.advisory]
    if ($record.withdrawn) { continue }
    $finding = @{source='OSV'; id=$match.advisory; component=$match.package; version=$match.version; severity=$record.level}
    if (-not $record -or $record.level -notin ($high + $lower) -or
        -not $queries["$($match.ecosystem)|$key"]) {
        $finding.reason = 'Falta detalle de severidad o inventario para la coordenada.'
        $pending.Add($finding)
        continue
    }
    $origins = @($pluginOrigins[$key] | Sort-Object -Unique -CaseSensitive)
    $candidate = $match.ecosystem -ceq 'Maven' -and
        $match.package.StartsWith("$($policy.auxiliaryGroup):", [StringComparison]::Ordinal) -and
        $match.version -ceq $policy.auxiliaryVersion -and $pluginKeys[$key] -and
        $origins.Count -eq 1 -and $origins[0] -ceq $policy.auxiliaryPlugin
    $paths = switch -CaseSensitive ($match.ecosystem) {
        'Maven' { $domains[$key] }
        'npm' { $npmScopes[$key] }
    }
    if ($candidate -and -not $paths -and -not $siteOrJettyUsed -and -not $runtimeHasAuxiliary) {
        $finding.domain = 'herramientas-auxiliares'
        if ($auxiliaryIsolated) {
            $finding.reason = "Aislado en $($policy.auxiliaryPlugin) según $($policy.decision)."
            $auxiliary.Add($finding)
        } else {
            $finding.reason = 'Falta evidencia vigente de aislamiento.'
            $pending.Add($finding)
        }
        continue
    }
    if ($match.ecosystem -ceq 'Maven' -and $pluginKeys[$key]) { $paths = @($paths) + 'cadena-construccion' }
    if ($candidate -and $runtimeHasAuxiliary) { $paths = @($paths) + 'dependencias-runtime' }
    $finding.domain = @($paths | Where-Object { $_ } | Sort-Object -Unique) -join ', '
    if (-not $finding.domain) {
        $finding.reason = 'Coordenada sin atribución a un inventario conocido.'
        $pending.Add($finding)
    } elseif ($record.level -in $high) {
        $finding.reason = 'Aviso alto o crítico dentro del alcance.'
        $blocking.Add($finding)
    } else {
        $finding.reason = 'Aviso de severidad baja o media dentro del alcance.'
        $residual.Add($finding)
    }
}

$osBlockers = 0
foreach ($issue in $trivy.Results.Vulnerabilities | Where-Object { $_ }) {
    $finding = @{source='Trivy'; id=$issue.VulnerabilityID; component=$issue.PkgName;
        version=$issue.InstalledVersion; severity=$issue.Severity; domain='infraestructura'; reason='Paquete del sistema operativo de la imagen.'}
    if ($issue.Severity -in $high) {
        $osBlockers++
        $blocking.Add($finding)
    } elseif ($issue.Severity -in $lower) {
        $residual.Add($finding)
    } else {
        $pending.Add($finding)
    }
}
if (-not $image.database.Version -or $image.components -lt 1 -or
    -not $trivy.Metadata.OS.Family -or $image.blocking -ne $osBlockers) {
    $failures.Add('Trivy: análisis incompleto o inconsistente con el resumen del sistema operativo.')
}
if ($blocking.Count -gt 0) { $failures.Add("Hallazgos bloqueantes dentro del alcance: $($blocking.id -join ', ').") }
if ($pending.Count -gt 0) { $failures.Add("Hallazgos pendientes de clasificación: $($pending.id -join ', ').") }
$passed = $failures.Count -eq 0
[ordered]@{
    utc=[DateTime]::UtcNow.ToString('o'); status=$(if ($passed) { 'APROBADO' } else { 'FALLIDO' })
    decision=$policy.decision; jarSha256=$runtimeHash; imageId=$image.imageId
    scopeEvidenceValid=($bound -and $executionComplete); auxiliaryIsolation=$auxiliaryIsolated
    blocking=$blocking.ToArray(); auxiliary=$auxiliary.ToArray(); residual=$residual.ToArray()
    pending=$pending.ToArray(); reviewedSast=$reviewedFindings.ToArray(); errors=$failures.ToArray()
} | ConvertTo-Json -Depth 14 | Set-Content -LiteralPath (Join-Path $Reports 'gate.json') -Encoding utf8
if (-not $passed) { throw ($failures -join [Environment]::NewLine) }
Write-Host "G5 aprobado. Fuera del alcance: $($auxiliary.Count). Residuales: $($residual.Count)."
