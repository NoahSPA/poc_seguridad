#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('Start','Stop','Status','Restart')][string]$Action,
    [Parameter(Mandatory)][ValidateSet('Docker','Local')][string]$Mode,
    [Parameter(Mandatory)][ValidateSet('All','Backend','Frontend','Observatory')][string]$Component,
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$root = Split-Path -Parent $PSScriptRoot
$state = Join-Path $root '.poc/runtime'
$parts = if ($Component -eq 'All') { @('Backend','Frontend','Observatory') } else { @($Component) }
$serviceNames = @{ Backend = 'app'; Frontend = 'frontend'; Observatory = 'observatory' }

function Get-Port([string]$name, [int]$default) {
    $value = [Environment]::GetEnvironmentVariable($name)
    if (!$value) { return $default }
    $port = 0
    if (![int]::TryParse($value, [ref]$port) -or $port -lt 1 -or $port -gt 65535) {
        throw "$name debe ser un puerto entre 1 y 65535."
    }
    return $port
}

function Assert-FreePort([int]$port) {
    $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $port)
    $listener.ExclusiveAddressUse = $true
    try { $listener.Start() } catch { throw "El puerto 127.0.0.1:$port está ocupado o reservado." }
    finally { $listener.Stop() }
}

function Get-Endpoint([string]$part) {
    switch ($part) {
        Backend {
            $port = if ($Mode -eq 'Docker') { Get-Port UNIJUD_PORT 8443 } else { Get-Port SERVER_PORT 8443 }
            "https://127.0.0.1:$port/"
        }
        Frontend { "https://127.0.0.1:$(Get-Port UNIJUD_FRONTEND_PORT 4200)/" }
        Observatory { "http://127.0.0.1:$(Get-Port OBSERVATORY_PORT 4173)/data.js" }
    }
}

function Test-Endpoint([string]$uri) {
    try {
        # Probe only the local developer endpoint, without cookies or credentials.
        $response = Invoke-WebRequest -Uri $uri -SkipCertificateCheck -TimeoutSec 2 -MaximumRedirection 0 -NoProxy
        return $response.StatusCode -eq 200
    } catch { return $false }
}

function Get-LocalRun([string]$part) {
    $file = Join-Path $state "$part.json"
    if (!(Test-Path -LiteralPath $file -PathType Leaf)) { return }
    $record = Get-Content -LiteralPath $file -Raw | ConvertFrom-Json
    $process = Get-Process -Id $record.Id -ErrorAction SilentlyContinue
    if ($process -and $process.StartTime.ToFileTimeUtc().ToString() -eq $record.StartTime -and
        $process.ProcessName -eq 'pwsh') {
        [pscustomobject]@{ Process = $process; Uri = $record.Uri }
    }
}

function Assert-Oracle {
    $jdbc = $env:SPRING_DATASOURCE_URL ?? 'jdbc:oracle:thin:@//127.0.0.1:11521/UNIJUDPDB'
    foreach ($url in @($jdbc, ($env:POC_AUDIT_JDBC_URL ?? $jdbc)) | Select-Object -Unique) {
        if ($url -notmatch '^jdbc:oracle:thin:@(?<target>//(?:\[[0-9a-f:]+\]|[a-z0-9.-]+):[0-9]+/[a-z0-9_.-]+)$') {
            throw 'Configura Oracle aislado con jdbc:oracle:thin:@//host:puerto/servicio en las URL JDBC.'
        }
        $endpoint = [uri]("tcp:" + $Matches.target)
        $client = [Net.Sockets.TcpClient]::new()
        try {
            [void]$client.ConnectAsync($endpoint.DnsSafeHost, $endpoint.Port).WaitAsync([TimeSpan]::FromSeconds(3)).GetAwaiter().GetResult()
        } catch {
            throw "Oracle aislado no disponible en $($endpoint.Authority). Inicia el listener y aprovisiona UNIJUDPDB y AUDIT_OWNER según la Guía Rápida."
        } finally { $client.Dispose() }
    }
    foreach ($pair in @(
        @('SPRING_DATASOURCE_PASSWORD','ORACLE_JUDICIAL_PASSWORD'),
        @('POC_AUDIT_DB_WRITER_PASSWORD','POC_AUDIT_DB_WRITER_PASSWORD'),
        @('POC_AUDIT_DB_READER_PASSWORD','POC_AUDIT_DB_READER_PASSWORD')
    )) {
        if (![Environment]::GetEnvironmentVariable($pair[0]) -and
            !(Test-Path -LiteralPath (Join-Path $root ".poc/docker-secrets/bd/$($pair[1])") -PathType Leaf)) {
            throw "Configura $($pair[0]) o el archivo sintético .poc/docker-secrets/bd/$($pair[1])."
        }
    }
}

function Start-LocalRun([string]$part, [string]$uri) {
    $launch = Join-Path $PSScriptRoot 'run-component.ps1'
    $arguments = @('-NoProfile', '-NonInteractive', '-File', ('"' + $launch + '"'), '-Component', $part)
    if ($SkipBuild) { $arguments += '-SkipBuild' }
    $previousLogin = $env:POC_LOGIN_PASSWORD
    try {
        if ($part -eq 'Backend' -and !$previousLogin) {
            $layoutScript = Join-Path $root 'docker/scripts/secrets-layout.ps1'
            . $layoutScript
            $layout = Initialize-UnijudSecretLayout -ProjectRoot $root
            $loginFile = Get-UnijudSecretPath -Name 'POC_LOGIN_PASSWORD' -Layout $layout
            if (!(Test-Path -LiteralPath $loginFile -PathType Leaf)) {
                [IO.File]::WriteAllText($loginFile, [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(24)))
            }
            $env:POC_LOGIN_PASSWORD = [IO.File]::ReadAllText($loginFile).Trim()
            Write-Host "Clave sintética de consulta-demo en $loginFile"
        }
        $childEnvironment = @{ SERVER_ADDRESS = '127.0.0.1'; UNIJUD_PROXY_COMPOSE = $null }
        if ($part -ne 'Backend') {
            foreach ($entry in (Get-ChildItem Env: | Where-Object Name -Match '^(POC_|SPRING_DATASOURCE_|ORACLE_PASSWORD$)')) {
                $childEnvironment[$entry.Name] = $null
            }
        }
        # A separate visible Windows console is required for the component logs.
        $process = Start-Process -FilePath (Join-Path $PSHOME 'pwsh.exe') -ArgumentList $arguments `
            -WorkingDirectory (Join-Path $root $part.ToLowerInvariant()) -Environment $childEnvironment -WindowStyle Normal -PassThru
    } finally { $env:POC_LOGIN_PASSWORD = $previousLogin }
    @{
        Id = $process.Id
        StartTime = $process.StartTime.ToFileTimeUtc().ToString()
        Uri = $uri
    } | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $state "$part.json")
    $timeout = [Diagnostics.Stopwatch]::StartNew()
    do {
        if ($process.HasExited) {
            throw "$part terminó con código $($process.ExitCode). Log: $state/$part-$($process.Id).log"
        }
        $applicationReady = $part -ne 'Backend' -or
            (Test-Path -LiteralPath (Join-Path $state "Backend-$($process.Id).ready") -PathType Leaf)
        if ($applicationReady -and (Test-Endpoint $uri)) {
            Write-Host "$part disponible en $($uri -replace '/data\.js$', '/') (PID $($process.Id))."
            return
        }
        Start-Sleep -Seconds 2
    } while ($timeout.Elapsed.TotalMinutes -lt 10)
    throw "$part no respondió en $uri. Revisa su consola o ejecuta stop.ps1 -Mode Local -Component $part."
}

function Invoke-Local([string]$operation) {
    if ($operation -ne 'Start') {
        foreach ($part in $parts) {
            $run = Get-LocalRun $part
            if (!$run) { Write-Host "$part detenido."; continue }
            if ($operation -eq 'Stop') {
                $run.Process.Kill($true)
                if (!$run.Process.WaitForExit(10000)) { throw "$part sigue en ejecución." }
                Remove-Item -LiteralPath (Join-Path $state "$part.json")
                if ($part -eq 'Backend') {
                    $tls = Join-Path $state "backend-tls-$($run.Process.Id)"
                    foreach ($file in @("$tls/localhost.p12", "$tls/localhost.pem", (Join-Path $state "Backend-$($run.Process.Id).ready"))) {
                        if (Test-Path -LiteralPath $file -PathType Leaf) { Remove-Item -LiteralPath $file }
                    }
                    if (Test-Path -LiteralPath $tls -PathType Container) { [IO.Directory]::Delete($tls, $false) }
                }
                Write-Host "$part detenido."
            } else {
                $health = if (Test-Endpoint $run.Uri) { 'disponible' } else { 'sin respuesta HTTP' }
                Write-Host "$part $health en $($run.Uri) (PID $($run.Process.Id))."
            }
        }
        return
    }
    $endpoints = @{}
    $ports = @()
    foreach ($part in $parts) {
        $endpoints[$part] = Get-Endpoint $part
        if (Get-LocalRun $part) { continue }
        $port = ([uri]$endpoints[$part]).Port
        if ($port -in $ports) { throw "Dos componentes solicitan el puerto $port." }
        $ports += $port
        Assert-FreePort $port
    }
    if ('Backend' -in $parts -and !(Get-LocalRun Backend)) { Assert-Oracle }
    if (@($parts | Where-Object { !(Get-LocalRun $_) }).Count) {
        & (Join-Path $PSScriptRoot 'bootstrap.ps1') -NodeOnly:('Backend' -notin $parts)
        New-Item -ItemType Directory -Force -Path $state | Out-Null
    }
    foreach ($part in $parts) {
        $run = Get-LocalRun $part
        if ($run) {
            if (!(Test-Endpoint $run.Uri)) { throw "$part ya tiene un proceso administrado y no responde. Revisa status.ps1 o reinícialo." }
            Write-Host "$part ya está disponible en $($run.Uri)."
        } else { Start-LocalRun $part $endpoints[$part] }
    }
}

function Get-DockerContainer([string]$service) {
    $name = switch ($service) {
        frontend { 'unijud-poc-frontend-1' }
        observatory { 'unijud-poc-observatory-1' }
        default { "unijud-$service" }
    }
    docker --context desktop-linux ps -a --filter 'label=com.docker.compose.project=unijud-poc' `
        --filter "label=com.docker.compose.service=$service" --filter "name=^/$name$" --format '{{.ID}}'
}

function Invoke-Docker([string]$operation) {
    if (!(Get-Command docker -CommandType Application -ErrorAction SilentlyContinue)) { throw 'Instala Docker Desktop con motor Linux y Compose.' }
    docker --context desktop-linux info --format '{{.ServerVersion}}' | Out-Null
    docker --context desktop-linux compose version --short | Out-Null
    $services = @($parts | ForEach-Object { $serviceNames[$_] })
    if ($operation -ne 'Start') {
        if ($Component -eq 'All') { $services += 'oracle' }
        foreach ($service in $services) {
            $containers = @(Get-DockerContainer $service)
            if (!$containers.Count) { Write-Host "$service sin contenedor."; continue }
            if ($operation -eq 'Stop') {
                $stopOptions = if ($service -eq 'oracle') { @('--time', '120') }
                docker --context desktop-linux stop @stopOptions @containers | Out-Null
                Write-Host "$service detenido."
            } else {
                docker --context desktop-linux inspect --format '{{.Name}} {{.State.Status}}{{if .State.Running}}{{with index .State "Health"}} {{.Status}}{{end}}{{else}} (salida {{.State.ExitCode}}){{end}}' @containers
            }
        }
        return
    }
    $ports = @()
    $oraclePort = if ('Backend' -in $parts) { Get-Port UNIJUD_ORACLE_PORT 11521 }
    foreach ($part in $parts) {
        $port = ([uri](Get-Endpoint $part)).Port
        if ($port -in $ports -or ($port -eq $oraclePort -and 'Backend' -in $parts)) { throw "Dos servicios solicitan el puerto $port." }
        $ports += $port
        $container = Get-DockerContainer $serviceNames[$part]
        $published = if ($container) { docker --context desktop-linux inspect --format '{{range .NetworkSettings.Ports}}{{range .}}{{.HostIp}}:{{.HostPort}} {{end}}{{end}}' $container }
        if ("$published" -notmatch "\b(127\.0\.0\.1|0\.0\.0\.0):$port\s") { Assert-FreePort $port }
    }
    $compose = @('--context','desktop-linux','compose','--project-name','unijud-poc')
    $oldPassword = $env:ORACLE_PASSWORD
    try {
        if ('Backend' -in $parts) {
            if (!$env:ORACLE_19C_IMAGE) { throw 'Define ORACLE_19C_IMAGE con la imagen Oracle 19c autorizada.' }
            $oracle = Get-DockerContainer oracle
            $published = if ($oracle) { docker --context desktop-linux inspect --format '{{range .NetworkSettings.Ports}}{{range .}}{{.HostIp}}:{{.HostPort}} {{end}}{{end}}' $oracle }
            if ("$published" -notmatch "\b(127\.0\.0\.1|0\.0\.0\.0):$oraclePort\s") { Assert-FreePort $oraclePort }
            $path = & (Join-Path $root 'docker/scripts/prepare-secrets.ps1')
            $env:ORACLE_PASSWORD = [IO.File]::ReadAllText($path).Trim()
            $compose += '-f', (Join-Path $root 'docker/compose/compose.yaml')
        }
        $compose += '-f', (Join-Path $root 'docker/compose/ui.yaml')
        docker @compose config --quiet
        if (!$SkipBuild) { docker @compose build @services }
        docker @compose up --no-build --wait --wait-timeout 1800 @services
        foreach ($part in $parts) {
            $uri = Get-Endpoint $part
            if (!(Test-Endpoint $uri)) { throw "$part no responde desde el host en $uri." }
            Write-Host "$part disponible en $($uri -replace '/data\.js$', '/')."
        }
        if ('Backend' -in $parts) {
            Write-Host 'Cuenta consulta-demo. Clave: .poc/docker-secrets/sistema/POC_LOGIN_PASSWORD'
            Write-Host 'TOTP en una consola privada: .\scripts\totp-code.ps1 -SecretFile .poc/docker-secrets/sistema/POC_LOGIN_TOTP_SECRET'
        }
    } finally { $env:ORACLE_PASSWORD = $oldPassword }
}

$workspaceKey = [Convert]::ToHexString([Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($root.ToUpperInvariant())))
$mutex = [Threading.Mutex]::new($false, "Local\UNIJUD-$workspaceKey")
$locked = $false
try {
    try { $locked = $mutex.WaitOne(0) } catch [Threading.AbandonedMutexException] { $locked = $true }
    if (!$locked) { throw 'Hay otra operación de ciclo de vida en curso en este repositorio.' }
    $invoke = if ($Mode -eq 'Docker') { 'Invoke-Docker' } else { 'Invoke-Local' }
    if ($Action -eq 'Restart') { & $invoke Stop; & $invoke Start }
    else { & $invoke $Action }
} finally {
    if ($locked) { $mutex.ReleaseMutex() }
    $mutex.Dispose()
}
