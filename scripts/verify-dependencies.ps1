#Requires -Version 7.4
[CmdletBinding()]
param(
    [string]$Results = 'backend/target/g5-dependencies',
    [switch]$QueryOsv,
    [string]$PluginResolution,
    [string]$MavenRepository,
    [string]$ContainerMavenRepository,
    [string]$JarPath,
    [string]$TestReportPath,
    [string]$MavenDistribution
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = Split-Path -Parent $PSScriptRoot
$Results = [IO.Path]::GetFullPath($Results)
if (Test-Path -LiteralPath $Results) { throw 'Usa un directorio nuevo para esta ejecución.' }
$jar = if ($JarPath) { [IO.Path]::GetFullPath($JarPath) } else { Join-Path $root 'backend/target/unijud-poc-0.1.0-SNAPSHOT.jar' }
$testReport = if ($TestReportPath) { [IO.Path]::GetFullPath($TestReportPath) } else {
    Join-Path $root 'backend/target/surefire-reports/TEST-cl.unijud.poc.PublicCaseIntegrationTest.xml'
}
if (-not (Test-Path -LiteralPath $jar) -or -not (Test-Path -LiteralPath $testReport)) {
    throw 'Ejecuta scripts/start.ps1 -BuildOnly antes de generar el inventario.'
}
if ($MavenRepository) {
    $repo = (Resolve-Path -LiteralPath $MavenRepository).Path
    $npmCommand = Get-Command npm -CommandType Application | Select-Object -First 1 -ExpandProperty Source
    $npmPrefix = @()
} else {
    $tools = & (Join-Path $PSScriptRoot 'bootstrap.ps1') -PassThru
    $npmCommand = Join-Path $tools.Node 'node.exe'
    $npmPrefix = @((Join-Path $tools.Node 'node_modules/npm/bin/npm-cli.js'), '--cache', (Join-Path $tools.Cache 'npm'))
    $repo = Join-Path $tools.Cache 'maven'
    if (-not $MavenDistribution) { $MavenDistribution = $tools.Maven }
}
New-Item -ItemType Directory -Path $Results | Out-Null

function MavenComponent([string]$PackagePath, [string]$Digest, [string]$Classifier = '') {
    $parts = $PackagePath.Replace('\', '/').Split('/')
    if ($parts.Count -lt 4) { throw "Ruta Maven sin coordenadas: $PackagePath" }
    $group = $parts[0..($parts.Count - 4)] -join '.'
    $name = $parts[-3]
    $version = $parts[-2]
    $suffix = if ($Classifier) { "-$Classifier" } else { '' }
    if ($parts[-1] -cne "$name-$version$suffix.jar") { throw "Clasificador Maven inesperado: $PackagePath" }
    $purl = "pkg:maven/$group/$name@$version"
    if ($Classifier) { $purl += "?classifier=$([uri]::EscapeDataString($Classifier))" }
    [ordered]@{type='library'; group=$group; name=$name; version=$version; purl=$purl; 'bom-ref'=$purl;
        hashes=@(@{alg='SHA-256'; content=$Digest})}
}

function WriteBom([string]$Name, $Components, $RootHash, $Application) {
    if (-not $Application) { $Application = @{type='application'; group='cl.unijud.poc'; name='unijud-poc'; version='0.1.0-SNAPSHOT'} }
    if ($RootHash) { $Application.hashes = @(@{alg='SHA-256'; content=$RootHash}) }
    [ordered]@{
        '$schema'='http://cyclonedx.org/schema/bom-1.5.schema.json'
        bomFormat='CycloneDX'; specVersion='1.5'; version=1
        metadata=@{component=$Application}
        components=@($Components | Sort-Object { $_.purl })
    } | ConvertTo-Json -Depth 25 | Set-Content -LiteralPath (Join-Path $Results "$Name.cdx.json") -Encoding utf8
}

$cached = Get-ChildItem -LiteralPath $repo -Recurse -File -Filter '*.jar' | Group-Object Name -AsHashTable
$archive = [IO.Compression.ZipFile]::OpenRead($jar)
try {
    $runtime = foreach ($entry in $archive.Entries) {
        if ($entry.FullName -notlike 'BOOT-INF/lib/*.jar') { continue }
        $stream = $entry.Open()
        try { $digest = (Get-FileHash -InputStream $stream).Hash.ToLowerInvariant() } finally { $stream.Dispose() }
        if ($entry.Name -match '^spring-boot-jarmode-tools-(.+)\.jar$') {
            $bootVersion = $Matches[1]
            $bootGroup = 'org/springframework/boot'
            $loader = Join-Path $repo "$bootGroup/spring-boot-loader-tools/$bootVersion/spring-boot-loader-tools-$bootVersion.jar"
            $loaderZip = [IO.Compression.ZipFile]::OpenRead($loader)
            try {
                $embedded = $loaderZip.GetEntry('META-INF/jarmode/spring-boot-jarmode-tools.jar').Open()
                try { $embeddedHash = (Get-FileHash -InputStream $embedded).Hash } finally { $embedded.Dispose() }
            } finally { $loaderZip.Dispose() }
            if ($embeddedHash -ne $digest) { throw "Jarmode no coincide con el empaquetador Spring Boot $bootVersion." }
            MavenComponent "$bootGroup/spring-boot-jarmode-tools/$bootVersion/$($entry.Name)" $digest
            continue
        }
        $candidates = @($cached[$entry.Name] | Where-Object { $_ -and (Get-FileHash -LiteralPath $_.FullName).Hash -eq $digest })
        if ($candidates.Count -ne 1) { throw "No hay coordenada Maven inequívoca para $($entry.Name)." }
        MavenComponent ([IO.Path]::GetRelativePath($repo, $candidates[0].FullName)) $digest
    }
} finally { $archive.Dispose() }
if (@($runtime).Count -eq 0) { throw 'El JAR no contiene dependencias.' }
WriteBom 'backend-runtime' $runtime ((Get-FileHash -LiteralPath $jar).Hash.ToLowerInvariant())

[xml]$report = Get-Content -LiteralPath $testReport -Raw
$classpath = ($report.testsuite.properties.property | Where-Object name -CEQ 'surefire.test.class.path').value
$separator = if ($ContainerMavenRepository) { ':' } else { [IO.Path]::PathSeparator }
$testDependencies = foreach ($entry in ($classpath.Split($separator) | Sort-Object -Unique)) {
    if ($entry -notlike '*.jar') { continue }
    $path = $entry
    if ($ContainerMavenRepository) {
        $prefix = $ContainerMavenRepository.TrimEnd('/') + '/'
        if (-not $entry.StartsWith($prefix, [StringComparison]::Ordinal)) { throw 'Classpath fuera del repositorio del contenedor.' }
        $path = Join-Path $repo $entry.Substring($prefix.Length)
    }
    $relative = [IO.Path]::GetRelativePath($repo, $path)
    if ($relative.StartsWith('..') -or [IO.Path]::IsPathRooted($relative)) { throw 'Dependencia de test fuera de la caché Maven.' }
    MavenComponent $relative (Get-FileHash -LiteralPath $path).Hash.ToLowerInvariant()
}
if (@($testDependencies).Count -eq 0) { throw 'Classpath de Surefire vacío.' }
WriteBom 'backend-test' $testDependencies $null

$pluginDependencies = @()
if ($PluginResolution) {
    $pluginDependencies = @(
        foreach ($line in (Get-Content -LiteralPath $PluginResolution)) {
            if ($line -notmatch '^\s+\S') { continue }
            $coordinates = $line.Trim().Split(':')
            if ($coordinates.Count -notin 4, 5 -or $coordinates[2] -cne 'jar') {
                throw "Coordenada de plugin no reconocida: $line"
            }
            $group, $name, $version = $coordinates[0], $coordinates[1], $coordinates[-1]
            $classifier = if ($coordinates.Count -eq 5) { $coordinates[3] } else { '' }
            $suffix = if ($classifier) { "-$classifier" } else { '' }
            $path = "$($group.Replace('.', '/'))/$name/$version/$name-$version$suffix.jar"
            MavenComponent $path ((Get-FileHash -LiteralPath (Join-Path $repo $path)).Hash.ToLowerInvariant()) $classifier
        }
    )
    $pluginDependencies = @($pluginDependencies | Sort-Object { $_.purl } -Unique)
    if ($pluginDependencies.Count -eq 0) { throw 'Inventario de plugins vacío.' }
    WriteBom 'backend-build-plugins' $pluginDependencies $null
    Copy-Item -LiteralPath $PluginResolution -Destination (Join-Path $Results 'maven-resolution.txt')
}

$distribution = @()
if ($MavenDistribution) {
    # Estos JAR del ZIP oficial no incluyen pom.properties propio.
    $distributionCoordinates = @{
        'aopalliance-1.0.jar'='aopalliance/aopalliance/1.0'
        'asm-9.9.1.jar'='org/ow2/asm/asm/9.9.1'
        'asm-9.11.1.jar'='org/ow2/asm/asm/9.11.1'
        'guice-5.1.0-classes.jar'='com/google/inject/guice/5.1.0'
        'javax.inject-1.jar'='javax/inject/javax.inject/1'
        'jspecify-1.0.0.jar'='org/jspecify/jspecify/1.0.0'
        'jspecify-1.0.1.jar'='org/jspecify/jspecify/1.0.1'
    }
    $distributionDirectories = @((Join-Path $MavenDistribution 'lib'), (Join-Path $MavenDistribution 'boot'))
    $distribution = @(foreach ($library in Get-ChildItem -LiteralPath $distributionDirectories -File -Filter '*.jar') {
        $digest = (Get-FileHash -LiteralPath $library.FullName).Hash.ToLowerInvariant()
        if ($distributionCoordinates.ContainsKey($library.Name)) {
            $classifier = if ($library.Name -ceq 'guice-5.1.0-classes.jar') { 'classes' } else { '' }
            MavenComponent "$($distributionCoordinates[$library.Name])/$($library.Name)" $digest $classifier
            continue
        }
        $zip = [IO.Compression.ZipFile]::OpenRead($library.FullName)
        try {
            $own = @($zip.Entries | Where-Object {
                $_.FullName -match '^META-INF/maven/([^/]+)/([^/]+)/pom\.properties$' -and
                    $library.Name.StartsWith($Matches[2] + '-', [StringComparison]::Ordinal)
            })
            if ($own.Count -ne 1) { throw "Metadatos Maven ambiguos en $($library.Name)." }
            $reader = [IO.StreamReader]::new($own[0].Open())
            try { $properties = ConvertFrom-StringData $reader.ReadToEnd() } finally { $reader.Dispose() }
            $path = "$($properties.groupId.Replace('.', '/'))/$($properties.artifactId)/$($properties.version)/$($library.Name)"
            MavenComponent $path $digest
        } finally { $zip.Dispose() }
    })
    $core = @($distribution | Where-Object { $_.group -ceq 'org.apache.maven' -and $_.name -ceq 'maven-core' })
    if ($core.Count -ne 1) { throw 'No se pudo identificar Maven en el inventario de su distribución.' }
    WriteBom 'maven-distribution' $distribution $null @{type='application'; group='org.apache.maven'; name='apache-maven'; version=$core[0].version}
}

$queries = [Collections.Generic.List[object]]::new()
foreach ($component in @($runtime) + @($testDependencies) + @($pluginDependencies) + @($distribution)) {
    $queries.Add(@{package=@{ecosystem='Maven'; name="$($component.group):$($component.name)"}; version=$component.version})
}
foreach ($project in 'frontend', 'observatory') {
    Push-Location -LiteralPath (Join-Path $root $project)
    try {
        & $npmCommand @npmPrefix sbom --package-lock-only --sbom-format cyclonedx |
            Set-Content -LiteralPath (Join-Path $Results "$project.cdx.json") -Encoding utf8
        $lock = Get-Content -LiteralPath 'package-lock.json' -Raw | ConvertFrom-Json -AsHashtable
        foreach ($entry in $lock.packages.GetEnumerator()) {
            if ($entry.Key -eq '') { continue }
            $item = $entry.Value
            $origin = $item
            if ($item.inBundle) {
                $parent = $entry.Key -replace '/node_modules/[^/]+(?:/[^/]+)?$', ''
                $origin = $lock.packages[$parent]
            }
            if (-not $origin.resolved -or ([uri]$origin.resolved).Host -cne 'registry.npmjs.org' -or -not $origin.integrity) {
                throw "Dependencia npm sin origen público e integridad: $($entry.Key)"
            }
            $name = if ($item.name) { $item.name } else { $entry.Key -replace '^.*node_modules/', '' }
            $queries.Add(@{package=@{ecosystem='npm'; name=$name}; version=$item.version})
        }
    } finally { Pop-Location }
}

$packages = @($queries | Group-Object { "$($_.package.ecosystem)|$($_.package.name)|$($_.version)" } |
    Sort-Object Name | ForEach-Object { $_.Group[0] })
@{queries=$packages} | ConvertTo-Json -Depth 10 | Set-Content -LiteralPath (Join-Path $Results 'osv-input.json') -Encoding utf8
if ($QueryOsv) {
    $control = @{package=@{ecosystem='Maven'; name='org.apache.logging.log4j:log4j-core'}; version='2.14.1'}
    $controlRequest = @{
        Method='Post'; Uri='https://api.osv.dev/v1/querybatch'; ContentType='application/json'
        TimeoutSec=60; Body=(@{queries=@($control)} | ConvertTo-Json -Depth 10 -Compress)
    }
    $controlResponse = Invoke-RestMethod @controlRequest
    $controlIds = @($controlResponse.results.vulns.id | Where-Object { $_ })
    if ($controlIds.Count -eq 0) { throw 'OSV no devolvió avisos para la coordenada de control pública.' }
    $hits = [Collections.Generic.List[object]]::new()
    $ids = [Collections.Generic.HashSet[string]]::new()
    for ($offset = 0; $offset -lt $packages.Count; $offset += 100) {
        $batch = @($packages[$offset..([math]::Min($offset + 99, $packages.Count - 1))])
        $request = @{
            Method='Post'; Uri='https://api.osv.dev/v1/querybatch'; ContentType='application/json'
            TimeoutSec=60; Body=(@{queries=$batch} | ConvertTo-Json -Depth 10 -Compress)
        }
        $response = Invoke-RestMethod @request
        if (@($response.results).Count -ne $batch.Count) { throw 'Respuesta incompleta de OSV.' }
        for ($index = 0; $index -lt $batch.Count; $index++) {
            if ($response.results[$index].next_page_token) { throw 'Respuesta paginada: ampliar el cliente antes de aceptar el análisis.' }
            foreach ($hit in $response.results[$index].vulns) {
                if ($hit.id) {
                    $hits.Add(@{ecosystem=$batch[$index].package.ecosystem; package=$batch[$index].package.name;
                        version=$batch[$index].version; advisory=$hit.id; modified=$hit.modified})
                    $null = $ids.Add($hit.id)
                }
            }
        }
    }
    $details = foreach ($id in ($ids | Sort-Object)) {
        $record = Invoke-RestMethod -Uri "https://api.osv.dev/v1/vulns/$([uri]::EscapeDataString($id))" -TimeoutSec 30
        @{id=$id; aliases=@($record.aliases); withdrawn=$record.withdrawn;
            severity=@($record.severity); level=$record.database_specific.severity; summary=$record.summary}
    }
    @{source='https://api.osv.dev/v1/querybatch'; utc=[DateTime]::UtcNow.ToString('o'); queried=$packages.Count;
        positiveControl=@{query=$control; advisories=$controlIds};
        matches=@($hits.ToArray()); advisories=@($details | Where-Object { $_ })} |
        ConvertTo-Json -Depth 15 | Set-Content -LiteralPath (Join-Path $Results 'osv-results.json') -Encoding utf8
}

Write-Host "Inventario generado para $($packages.Count) coordenadas únicas. Resultados: $Results"
