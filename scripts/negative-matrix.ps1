#Requires -Version 5.1
<#
.SYNOPSIS
  Recorre la matriz de endpoints y comprueba que una denegación no entrega contenido.
#>
[CmdletBinding()]
param([string]$BaseUrl = 'https://127.0.0.1:8443', [string]$Container = 'unijud-app')

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'totp-code.ps1')
$root = Split-Path -Parent $PSScriptRoot
$secrets = Join-Path $root '.poc\docker-secrets\sistema'
$dir = Join-Path $root 'evidence\authorization\negative-matrix'
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$cert = Join-Path $dir 'localhost.pem'
$pem = (docker exec $Container cat /tmp/unijud-tls/localhost.pem | Out-String).Trim()
if ($LASTEXITCODE -ne 0 -or $pem -notlike '*BEGIN CERTIFICATE*') { throw 'No se pudo leer el certificado vigente.' }
[System.IO.File]::WriteAllText($cert, $pem + "`n")

function Read-Secret([string]$Name) { (Get-Content -LiteralPath (Join-Path $secrets $Name) -Raw).Trim() }

function Invoke-Api {
    param([string]$Method, [string]$Path, [string]$Jar, [string]$Body, [string]$ContentType, [hashtable]$Headers = @{})
    $curlArgs = @('--silent', '--show-error', '--cacert', $cert, '--cookie', $Jar, '--cookie-jar', $Jar,
        '-o', '-', '-w', "`n__STATUS__:%{http_code}", '-X', $Method, "$BaseUrl$Path")
    foreach ($name in $Headers.Keys) { $curlArgs += @('-H', "${name}: $($Headers[$name])") }
    if ($Body) {
        $file = Join-Path $dir 'body.json'
        [System.IO.File]::WriteAllText($file, $Body)
        $curlArgs += @('--data-binary', "@$file")
        if ($ContentType) { $curlArgs += @('-H', "Content-Type: $ContentType") }
    }
    $raw = & curl.exe @curlArgs
    if ($LASTEXITCODE -ne 0) { throw "curl $LASTEXITCODE $Method $Path" }
    $text = ($raw | Out-String)
    $mark = $text.LastIndexOf('__STATUS__:')
    return @{ Status = [int]$text.Substring($mark + 11).Trim(); Body = $text.Substring(0, $mark).Trim() }
}

function Get-Csrf([string]$Jar) {
    $response = Invoke-Api GET '/api/v1/csrf' $Jar
    if ($response.Status -ne 200) { throw "CSRF $($response.Status)" }
    return ($response.Body | ConvertFrom-Json)
}

function Enter-Account([string]$User, [string]$Password, [string]$Totp, [string]$Jar) {
    if (Test-Path $Jar) { Remove-Item $Jar }
    $csrf = Get-Csrf $Jar
    $encodedSecret = Read-Secret $Totp
    $bodyPrefix = 'username=' + [uri]::EscapeDataString($User) + '&password=' + [uri]::EscapeDataString((Read-Secret $Password)) + '&otp='
    $otp = Get-UnijudTotpCode -EncodedSecret $encodedSecret
    $login = Invoke-Api POST '/api/v1/sesion' $Jar ($bodyPrefix + $otp) 'application/x-www-form-urlencoded' @{ $csrf.headerName = $csrf.token }
    if ($login.Status -eq 401) {
        # El backend consume un TOTP por ventana. Permite repetir el corte sin reutilizarlo.
        $seconds = 30 - ([DateTimeOffset]::UtcNow.ToUnixTimeSeconds() % 30) + 1
        Start-Sleep -Seconds $seconds
        $csrf = Get-Csrf $Jar
        $otp = Get-UnijudTotpCode -EncodedSecret $encodedSecret
        $login = Invoke-Api POST '/api/v1/sesion' $Jar ($bodyPrefix + $otp) 'application/x-www-form-urlencoded' @{ $csrf.headerName = $csrf.token }
    }
    if ($login.Status -ne 204) { throw "Login $User $($login.Status)" }
}

function Post-As([string]$Jar, [string]$Path, [string]$Body, [string]$Type = 'application/json') {
    $csrf = Get-Csrf $Jar
    Invoke-Api POST $Path $Jar $Body $Type @{ $csrf.headerName = $csrf.token }
}

$civil = Join-Path $dir 'civil.jar'
$labor = Join-Path $dir 'labor.jar'
$consulta = Join-Path $dir 'consulta.jar'
$auditor = Join-Path $dir 'auditor.jar'
Enter-Account 'lector-civil' 'POC_RESERVED_CIVIL_PASSWORD' 'POC_RESERVED_CIVIL_TOTP_SECRET' $civil
Enter-Account 'lector-laboral' 'POC_RESERVED_LABOR_PASSWORD' 'POC_RESERVED_LABOR_TOTP_SECRET' $labor
Enter-Account 'consulta-demo' 'POC_LOGIN_PASSWORD' 'POC_LOGIN_TOTP_SECRET' $consulta
Enter-Account 'auditor-demo' 'POC_AUDITOR_PASSWORD' 'POC_AUDITOR_TOTP_SECRET' $auditor

$causa = '{"rit":"C-310-2026","caratula":"Sintetica"}'
$documento = '{"rit":"C-310-2026","nombre":"sintetico","contenido":"no-entregar"}'
$estado = '{"rit":"C-310-2026","estado":"INGRESADA"}'
$rit = '{"rit":"C-310-2026"}'
$grant = '{"rit":"C-310-2026","beneficiario":"consulta-demo","minutos":1,"motivo":"sintetica"}'
$delegacion = '{"rit":"C-310-2026","beneficiario":"consulta-demo","duracionMinutos":1,"motivo":"sintetica"}'
$excepcional = '{"rit":"C-310-2026","beneficiario":"consulta-demo","duracionMinutos":1,"motivo":"sintetica","ticket":"POC-1"}'
$publica = '{"rit":"C-250-2026","estado":"En tramitación"}'
$rol = '{"usuario":"consulta-demo","rol":"AUDITOR"}'
$cuenta = '{"usuario":"consulta-demo"}'
$permiso = '{"rol":"AUDITOR","permiso":"CAUSA_LISTAR"}'
$borrador = '{"codigo":"POLITICA_BORRADOR","proposito":"sintetica"}'
$sesion = '{"usuario":"lector-civil"}'

$rutas = @(
    @{ Id = 'permisos'; Method = 'GET'; Path = '/api/v1/modelo/permisos'; Actor = $auditor; Esperado = 200 }
    @{ Id = 'causa'; Method = 'GET'; Path = '/api/v1/modelo/causas?rit=C-310-2026'; Actor = $auditor; Esperado = 403 }
    @{ Id = 'lista'; Method = 'GET'; Path = '/api/v1/modelo/causas'; Actor = $auditor; Esperado = 403 }
    @{ Id = 'alta-causa'; Method = 'POST'; Path = '/api/v1/modelo/causas'; Body = $causa; Actor = $auditor; Esperado = 403 }
    @{ Id = 'modificar-causa'; Method = 'POST'; Path = '/api/v1/modelo/causas/modificacion'; Body = $estado; Actor = $auditor; Esperado = 403 }
    @{ Id = 'alta-documento'; Method = 'POST'; Path = '/api/v1/modelo/documentos'; Body = $documento; Actor = $auditor; Esperado = 403 }
    @{ Id = 'lista-documentos'; Method = 'GET'; Path = '/api/v1/modelo/documentos?rit=C-310-2026'; Actor = $auditor; Esperado = 403 }
    @{ Id = 'descarga'; Method = 'GET'; Path = '/api/v1/modelo/documentos/00000000000000000000000000000001/contenido'; Actor = $auditor; Esperado = 403 }
    @{ Id = 'reserva'; Method = 'POST'; Path = '/api/v1/modelo/reservas'; Body = $rit; Actor = $auditor; Esperado = 403 }
    @{ Id = 'levantar'; Method = 'POST'; Path = '/api/v1/modelo/reservas/levantamiento'; Body = $rit; Actor = $auditor; Esperado = 403 }
    @{ Id = 'grant-modelo'; Method = 'POST'; Path = '/api/v1/modelo/autorizaciones'; Body = $grant; Actor = $auditor; Esperado = 403 }
    @{ Id = 'revocar-grant'; Method = 'POST'; Path = '/api/v1/modelo/autorizaciones/revocacion'; Body = '{"rit":"C-310-2026","beneficiario":"consulta-demo"}'; Actor = $auditor; Esperado = 403 }
    @{ Id = 'delegacion'; Method = 'POST'; Path = '/api/v1/delegaciones'; Body = $delegacion; Actor = $consulta; Esperado = 403 }
    @{ Id = 'reservada'; Method = 'GET'; Path = '/api/v1/causas/reservadas?rit=C-310-2026'; Actor = $labor; Esperado = 403 }
    @{ Id = 'auditoria'; Method = 'GET'; Path = '/api/v1/auditoria/eventos'; Actor = $consulta; Esperado = 403 }
    @{ Id = 'usuarios'; Method = 'POST'; Path = '/api/v1/modelo/usuarios'; Body = $cuenta; Actor = $auditor; Esperado = 403 }
    @{ Id = 'roles'; Method = 'POST'; Path = '/api/v1/modelo/roles'; Body = $rol; Actor = $auditor; Esperado = 403 }
    @{ Id = 'permiso-rol'; Method = 'POST'; Path = '/api/v1/modelo/permisos'; Body = $permiso; Actor = $consulta; Esperado = 403 }
    @{ Id = 'publica'; Method = 'GET'; Path = '/api/v1/causas/publicas?rit=C-310-2026'; Actor = $labor; Esperado = 404 }
    @{ Id = 'publica-alta'; Method = 'POST'; Path = '/api/v1/causas/publicas'; Body = $publica; Actor = $labor; Esperado = 403 }
    @{ Id = 'reservada-alta'; Method = 'POST'; Path = '/api/v1/causas/reservadas'; Body = $rit; Actor = $consulta; Esperado = 403 }
    @{ Id = 'posesion'; Method = 'POST'; Path = '/api/v1/posesion/desafio?rit=C-310-2026&operacion=RESERVADO'; Actor = $consulta; Esperado = 403 }
    @{ Id = 'verificacion'; Method = 'GET'; Path = '/api/v1/causas/reservadas/contenido/verificacion?rit=C-310-2026'; Actor = $labor; Esperado = 403 }
    @{ Id = 'contenido'; Method = 'GET'; Path = '/api/v1/causas/reservadas/contenido?rit=C-310-2026'; Actor = $labor; Esperado = 403 }
    @{ Id = 'simulacion'; Method = 'GET'; Path = '/api/v1/simulacion?rit=C-310-2026'; Actor = $consulta; Esperado = 403 }
    @{ Id = 'excepcional'; Method = 'GET'; Path = '/api/v1/simulacion/excepcional/contenido?rit=C-310-2026'; Actor = $consulta; Esperado = 403 }
    @{ Id = 'grant-excepcional'; Method = 'POST'; Path = '/api/v1/simulacion/grants'; Body = $excepcional; Actor = $consulta; Esperado = 403 }
    @{ Id = 'revocar-delegacion'; Method = 'POST'; Path = '/api/v1/delegaciones/00000000-0000-0000-0000-000000000001/revocacion'; Actor = $consulta; Esperado = 403 }
    @{ Id = 'transit-lectura'; Method = 'GET'; Path = '/api/v1/causas/reservadas/version-documental?rit=C-310-2026'; Actor = $labor; Esperado = 403 }
    @{ Id = 'transit-escritura'; Method = 'POST'; Path = '/api/v1/causas/reservadas/version-documental?rit=C-310-2026'; Body = 'x'; Type = 'application/octet-stream'; Actor = $labor; Esperado = 403 }
    @{ Id = 'perfil'; Method = 'GET'; Path = '/api/v1/perfil'; Actor = $null; Esperado = 401 }
    @{ Id = 'sesion'; Method = 'GET'; Path = '/api/v1/sesion'; Actor = $null; Esperado = 401 }
    @{ Id = 'revocar-sesion'; Method = 'POST'; Path = '/api/v1/sesion/revocacion'; Body = $sesion; Actor = $consulta; Esperado = 403 }
    @{ Id = 'reglas'; Method = 'GET'; Path = '/api/v1/modelo/reglas'; Actor = $consulta; Esperado = 403 }
    @{ Id = 'catalogo'; Method = 'GET'; Path = '/api/v1/modelo/catalogo/permisos'; Actor = $consulta; Esperado = 403 }
    @{ Id = 'definicion-rol'; Method = 'POST'; Path = '/api/v1/modelo/roles/definicion'; Body = '{"codigo":"X","nombre":"X","permisos":[]}'; Actor = $consulta; Esperado = 403 }
    @{ Id = 'borrador'; Method = 'POST'; Path = '/api/v1/modelo/politicas/borrador'; Body = $borrador; Actor = $consulta; Esperado = 403 }
    @{ Id = 'baja-usuario'; Method = 'POST'; Path = '/api/v1/modelo/usuarios/baja'; Body = $cuenta; Actor = $consulta; Esperado = 403 }
    @{ Id = 'cierre-rol'; Method = 'POST'; Path = '/api/v1/modelo/roles/cierre'; Body = '{"usuario":"consulta-demo","rol":"AUDITOR"}'; Actor = $consulta; Esperado = 403 }
    @{ Id = 'deny-all'; Method = 'GET'; Path = '/api/v1/no-catalogada'; Actor = $civil; Esperado = 403 }
)

$filas = @()
function Add-Row($id, $caso, $esperado, $response) {
    $denegacion = $esperado -in 401, 403, 409, 503
    $script:filas += [pscustomobject]@{
        id = $id; caso = $caso; esperado = $esperado; estado = $response.Status; bytes = $response.Body.Length
        entrego = $denegacion -and ($response.Body.Length -gt 0 -or $response.Body -match 'AUTORIZADO')
    }
}

foreach ($ruta in $rutas) {
    $anonJar = Join-Path $dir 'anon.jar'
    if (Test-Path $anonJar) { Remove-Item $anonJar }
    $type = if ($ruta.Type) { $ruta.Type } else { 'application/json' }
    if ($ruta.Method -eq 'POST') {
        $anon = Post-As $anonJar $ruta.Path $ruta.Body $type
    } else {
        $anon = Invoke-Api GET $ruta.Path $anonJar
    }
    Add-Row $ruta.Id '401' 401 $anon
    if ($ruta.Actor) {
        if ($ruta.Method -eq 'POST') { $deny = Post-As $ruta.Actor $ruta.Path $ruta.Body $type }
        else { $deny = Invoke-Api GET $ruta.Path $ruta.Actor }
        Add-Row $ruta.Id 'denegado' $ruta.Esperado $deny
    }
}

$conflicto = Post-As $consulta '/api/v1/causas/publicas' '{"rit":"C-250-2026","estado":"En tramitación"}'
Add-Row 'rit-ocupado' '409' 409 $conflicto
$modeloOcupado = Post-As $auditor '/api/v1/modelo/causas' $causa
Add-Row 'modelo-ocupado-o-denegado' '403' 403 $modeloOcupado

$alta = Post-As $civil '/api/v1/delegaciones' $delegacion
Add-Row 'grant-alta' '503-o-201' $(if ($alta.Status -eq 201) { 201 } else { 503 }) $alta
if ($alta.Status -eq 201) {
    $sql = Join-Path $dir 'expira.sql'
    [System.IO.File]::WriteAllText($sql, "UPDATE delegacion_causa SET expira = inicio + INTERVAL '1' SECOND WHERE beneficiario = 'consulta-demo' AND rit = 'C-310-2026';`nCOMMIT;`nEXIT`n")
    docker cp $sql unijud-oracle:/tmp/expira.sql | Out-Null
    docker exec unijud-oracle bash -lc 'sqlplus -L -s "UNIJUD_APP/$(cat /opt/unijud/secrets/bd/ORACLE_JUDICIAL_PASSWORD)@//localhost:1521/UNIJUDPDB" @/tmp/expira.sql' | Out-Null
    Start-Sleep -Seconds 2
    $expirado = Invoke-Api GET '/api/v1/causas/reservadas?rit=C-310-2026' $consulta
    Add-Row 'grant-expirado' '403' 403 $expirado
    $otra = Post-As $civil '/api/v1/delegaciones' $delegacion
    if ($otra.Status -eq 201) {
        $id = ($otra.Body | ConvertFrom-Json).id
        $revocada = Post-As $civil "/api/v1/delegaciones/$id/revocacion" ''
        Add-Row 'grant-revocacion' '204' 204 $revocada
        $despues = Invoke-Api GET '/api/v1/causas/reservadas?rit=C-310-2026' $consulta
        Add-Row 'grant-revocado' '403' 403 $despues
    }
}

$secMap = @{
    'permisos'='SEC-016'; 'causa'='SEC-003'; 'lista'='SEC-004'; 'alta-causa'='SEC-036'; 'modificar-causa'='SEC-037';
    'alta-documento'='SEC-017'; 'lista-documentos'='SEC-006'; 'descarga'='SEC-006'; 'reserva'='SEC-009'; 'levantar'='SEC-010';
    'grant-modelo'='SEC-008'; 'revocar-grant'='SEC-010'; 'auditoria'='SEC-023'; 'usuarios'='SEC-007'; 'roles'='SEC-029';
    'permiso-rol'='SEC-029'; 'perfil'='SEC-001'; 'sesion'='SEC-001'; 'revocar-sesion'='SEC-013'; 'reglas'='SEC-016';
    'catalogo'='SEC-016'; 'definicion-rol'='SEC-007'; 'borrador'='SEC-007'; 'baja-usuario'='SEC-007';
    'cierre-rol'='SEC-029'; 'deny-all'='SEC-028';
    'delegacion'='SEC-012'; 'reservada'='SEC-003'; 'publica-alta'='SEC-036'; 'reservada-alta'='SEC-037';
    'posesion'='SEC-027'; 'verificacion'='SEC-006'; 'simulacion'='SEC-020'; 'grant-excepcional'='SEC-021';
    'revocar-delegacion'='SEC-010'; 'rit-ocupado'='SEC-009'; 'grant-alta'='SEC-008'
}
$secResultados = @($filas | Where-Object { $secMap.ContainsKey($_.id) -and ($_.caso -eq 'denegado' -or $_.id -in @('perfil','sesion','rit-ocupado','grant-alta','modelo-ocupado-o-denegado')) } | ForEach-Object {
    $na = $_.estado -eq 404
    [pscustomobject]@{ secId = $secMap[$_.id]; caso = $_.id; estado = if ($na) { 'NO APLICABLE' } elseif ($_.estado -eq $_.esperado -and -not $_.entrego) { 'VERIFICADO' } else { 'FALLIDO' }; motivo = if ($na) { 'La ruta no está expuesta por el backend vigente; respuesta 404.' } elseif ($_.estado -eq $_.esperado -and -not $_.entrego) { 'Caso ejecutado y respuesta coincidente.' } else { "Esperado $($_.esperado), obtenido $($_.estado)." } }
})
$fallos = @($filas | Where-Object { $_.estado -ne $_.esperado -or $_.entrego })
[ordered]@{
    utc = [datetime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ')
    certificadoSha256 = (Get-FileHash -Algorithm SHA256 $cert).Hash
    filas = @($filas).Count
    fallos = @($fallos).Count
    detalle = @($fallos | ForEach-Object { "$($_.id) $($_.caso) obtuvo $($_.estado) bytes=$($_.bytes)" })
    secResultados = $secResultados
} | ConvertTo-Json | Tee-Object -FilePath (Join-Path $dir 'resultado.json') | Out-Host
$filas | Export-Csv -NoTypeInformation -Encoding utf8 (Join-Path $dir 'matriz.csv')
Remove-Item -Force $civil, $labor, $consulta, $auditor, (Join-Path $dir 'anon.jar'), (Join-Path $dir 'body.json') -ErrorAction SilentlyContinue
if (@($fallos).Count -gt 0) { exit 1 }
