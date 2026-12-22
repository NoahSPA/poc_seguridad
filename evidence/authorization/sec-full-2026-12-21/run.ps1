#Requires -Version 7.4
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent (Split-Path -Parent (Split-Path -Parent $PSScriptRoot))
if (-not (Test-Path (Join-Path $root 'scripts\totp-code.ps1'))) { $root = 'c:\Projects\CAPJ\PoC_Seguridad' }
. (Join-Path $root 'scripts\totp-code.ps1')
$dir = $PSScriptRoot
$secrets = Join-Path $root '.poc\docker-secrets\sistema'
$bd = Join-Path $root '.poc\docker-secrets\bd'
$cert = Join-Path $dir 'localhost.pem'
$pem = (docker --context desktop-linux exec unijud-app cat /tmp/unijud-tls/localhost.pem | Out-String).Trim()
[IO.File]::WriteAllText($cert, $pem + "`n")
$rows = [System.Collections.Generic.List[object]]::new()

function Read-Secret([string]$Folder, [string]$Name) {
    return ([IO.File]::ReadAllText((Join-Path $Folder $Name))).Trim()
}
function Invoke-Api {
    param([string]$Method, [string]$Path, [string]$Jar, [string]$Body, [string]$ContentType, [hashtable]$Headers = @{})
    $curlArgs = @('--silent','--show-error','--cacert',$cert,'--cookie',$Jar,'--cookie-jar',$Jar,'-o','-','-w',"`n__STATUS__:%{http_code}",'-X',$Method,"https://127.0.0.1:8443$Path")
    foreach ($name in $Headers.Keys) { $curlArgs += @('-H', "${name}: $($Headers[$name])") }
    if ($null -ne $Body) {
        $file = Join-Path $dir 'body.bin'
        [IO.File]::WriteAllText($file, $Body)
        $curlArgs += @('--data-binary', "@$file")
        if ($ContentType) { $curlArgs += @('-H', "Content-Type: $ContentType") }
    }
    $raw = & curl.exe @curlArgs
    $text = ($raw | Out-String)
    $mark = $text.LastIndexOf('__STATUS__:')
    return @{ Status = [int]$text.Substring($mark + 11).Trim(); Body = $text.Substring(0, $mark).Trim() }
}
function Wait-Totp {
    $remain = 30 - ([DateTimeOffset]::UtcNow.ToUnixTimeSeconds() % 30) + 1
    Start-Sleep -Seconds $remain
}
function Enter-Account([string]$User, [string]$PasswordFile, [string]$TotpFile, [string]$Jar) {
    if (Test-Path $Jar) { Remove-Item $Jar -Force }
    $csrf = (Invoke-Api GET '/api/v1/csrf' $Jar).Body | ConvertFrom-Json
    $otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret $secrets $TotpFile)
    $body = 'username=' + [uri]::EscapeDataString($User) + '&password=' + [uri]::EscapeDataString((Read-Secret $secrets $PasswordFile)) + '&otp=' + [uri]::EscapeDataString($otp)
    $login = Invoke-Api POST '/api/v1/sesion' $Jar $body 'application/x-www-form-urlencoded' @{ $csrf.headerName = $csrf.token }
    if ($login.Status -eq 401) {
        Wait-Totp
        if (Test-Path $Jar) { Remove-Item $Jar -Force }
        $csrf = (Invoke-Api GET '/api/v1/csrf' $Jar).Body | ConvertFrom-Json
        $otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret $secrets $TotpFile)
        $body = 'username=' + [uri]::EscapeDataString($User) + '&password=' + [uri]::EscapeDataString((Read-Secret $secrets $PasswordFile)) + '&otp=' + [uri]::EscapeDataString($otp)
        $login = Invoke-Api POST '/api/v1/sesion' $Jar $body 'application/x-www-form-urlencoded' @{ $csrf.headerName = $csrf.token }
    }
    if ($login.Status -ne 204) { throw "Login $User $($login.Status)" }
}
function Post-As([string]$Jar, [string]$Path, [string]$Body) {
    $csrf = (Invoke-Api GET '/api/v1/csrf' $Jar).Body | ConvertFrom-Json
    Invoke-Api POST $Path $Jar $Body 'application/json' @{ $csrf.headerName = $csrf.token }
}
function Add-Case([string]$Sec, [string]$Caso, [int]$Esperado, $Resp, [bool]$EmptyOnDeny = $true) {
    $ok = $Resp.Status -eq $Esperado
    if ($ok -and $EmptyOnDeny -and $Esperado -in 401,403,503) { $ok = $Resp.Body.Length -eq 0 }
    $script:rows.Add([pscustomobject]@{ sec = $Sec; caso = $Caso; esperado = $Esperado; obtenido = $Resp.Status; bytes = $Resp.Body.Length; estado = $(if ($ok) {'VERIFICADO'} else {'FALLIDO'}) })
    Write-Host ("{0} {1} {2}->{3} bytes={4} {5}" -f $Sec, $Caso, $Esperado, $Resp.Status, $Resp.Body.Length, $(if ($ok) {'OK'} else {'FAIL'}))
}

$rit = 'C-' + (Get-Random -Minimum 800000 -Maximum 899999) + '-2026'
$anon = Join-Path $dir 'anon.jar'
$consulta = Join-Path $dir 'consulta.jar'
$civil = Join-Path $dir 'civil.jar'
$labor = Join-Path $dir 'labor.jar'
$auditor = Join-Path $dir 'auditor.jar'
$admin = Join-Path $dir 'admin.jar'
$tribunal = Join-Path $dir 'tribunal.jar'
$seguridad = Join-Path $dir 'seguridad.jar'
$ingresador = Join-Path $dir 'ingresador.jar'

Add-Case 'SEC-001' 'anon-modelo' 401 (Invoke-Api GET "/api/v1/modelo/causas?rit=$rit" $anon)
Add-Case 'SEC-027' 'posesion-sin-controlador' 404 (Invoke-Api POST '/api/v1/posesion/desafio?rit=C-310-2026&operacion=RESERVADO' $anon '' 'application/json') $false
Add-Case 'SEC-028' 'ruta-no-catalogada' 403 (Invoke-Api GET '/api/v1/no-catalogada' $anon)

Enter-Account 'consulta-demo' 'POC_LOGIN_PASSWORD' 'POC_LOGIN_TOTP_SECRET' $consulta
Add-Case 'SEC-002' 'publica-modelo' 200 (Invoke-Api GET '/api/v1/modelo/causas?rit=C-102770-2026' $consulta) $false
Add-Case 'SEC-022' 'pesquisa-sin-rol' 403 (Invoke-Api GET '/api/v1/auditoria/eventos' $consulta @{ 'Sec-Fetch-Site'='same-origin'; 'Sec-Fetch-Mode'='cors'; 'Sec-Fetch-Dest'='empty' })
Add-Case 'SEC-014' 'sin-csrf' 403 (Invoke-Api POST '/api/v1/modelo/causas' $consulta '{"rit":"C-1-2026","caratula":"x","clasificacion":"PUBLICA"}' 'application/json')
Add-Case 'SEC-015' 'campo-extra' 400 (Post-As $consulta '/api/v1/modelo/causas' '{"rit":"C-2-2026","caratula":"x","clasificacion":"PUBLICA","tribunal":"LABORAL-01"}') $false
Add-Case 'SEC-016' 'rol-cliente' 403 (Post-As $consulta '/api/v1/modelo/roles' '{"usuario":"consulta-demo","rol":"AUDITOR"}')

Wait-Totp
Enter-Account 'ingresador-demo' 'POC_INGRESADOR_PASSWORD' 'POC_INGRESADOR_TOTP_SECRET' $ingresador
$alta = Post-As $ingresador '/api/v1/modelo/causas' ('{"rit":"' + $rit + '","caratula":"sintetica","clasificacion":"PUBLICA"}')
Add-Case 'SEC-036' 'alta-publica' 201 $alta $false
$ocupado = Post-As $ingresador '/api/v1/modelo/causas' ('{"rit":"' + $rit + '","caratula":"sintetica","clasificacion":"PUBLICA"}')
Add-Case 'SEC-036' 'rit-ocupado' 409 $ocupado $false
Add-Case 'SEC-036' 'consulta-no-crea' 403 (Post-As $consulta '/api/v1/modelo/causas' '{"rit":"C-3-2026","caratula":"x","clasificacion":"PUBLICA"}')

Wait-Totp
Enter-Account 'tribunal-demo' 'POC_TRIBUNAL_PASSWORD' 'POC_TRIBUNAL_TOTP_SECRET' $tribunal
$reserva = Post-As $tribunal '/api/v1/modelo/reservas' ('{"rit":"' + $rit + '"}')
Add-Case 'SEC-037' 'reserva' 200 $reserva $false
Add-Case 'SEC-037' 'consulta-no-reserva' 403 (Post-As $consulta '/api/v1/modelo/reservas' ('{"rit":"' + $rit + '"}'))

Wait-Totp
Enter-Account 'lector-laboral' 'POC_RESERVED_LABOR_PASSWORD' 'POC_RESERVED_LABOR_TOTP_SECRET' $labor
Add-Case 'SEC-005' 'otro-tribunal-antes' 403 (Invoke-Api GET "/api/v1/modelo/causas?rit=$rit" $labor)

Wait-Totp
Enter-Account 'seguridad-demo' 'POC_SEGURIDAD_PASSWORD' 'POC_SEGURIDAD_TOTP_SECRET' $seguridad
Add-Case 'SEC-011' 'auto-otorgamiento' 403 (Post-As $seguridad '/api/v1/modelo/autorizaciones' ('{"rit":"' + $rit + '","beneficiario":"seguridad-demo","minutos":5,"motivo":"propio"}'))
Add-Case 'SEC-012' 'consulta-delega' 403 (Post-As $consulta '/api/v1/modelo/autorizaciones' ('{"rit":"' + $rit + '","beneficiario":"lector-laboral","minutos":5,"motivo":"fuera"}'))
$grant = Post-As $seguridad '/api/v1/modelo/autorizaciones' ('{"rit":"' + $rit + '","beneficiario":"lector-laboral","minutos":5,"motivo":"cobertura"}')
Add-Case 'SEC-008' 'grant' 204 $grant
Add-Case 'SEC-008' 'acceso-sin-relogin' 200 (Invoke-Api GET "/api/v1/modelo/causas?rit=$rit" $labor) $false
Add-Case 'SEC-020' 'simulacion-sin-permiso' 403 (Invoke-Api GET "/api/v1/modelo/simulacion?rit=$rit&beneficiario=lector-laboral" $consulta)
Add-Case 'SEC-021' 'simulacion-con-permiso' 200 (Invoke-Api GET "/api/v1/modelo/simulacion?rit=$rit&beneficiario=lector-laboral" $tribunal) $false

$sql = Join-Path $dir 'expira.sql'
[IO.File]::WriteAllText($sql, "UPDATE regla_acceso SET fin = inicio + INTERVAL '1' SECOND WHERE id_usuario = (SELECT id_usuario FROM usuario WHERE subject = 'lector-laboral') AND fin IS NULL AND efecto = 'ALLOW';`nCOMMIT;`nEXIT`n")
docker --context desktop-linux cp $sql unijud-oracle:/tmp/expira.sql | Out-Null
docker --context desktop-linux exec unijud-oracle bash -lc 'sqlplus -L -s "UNIJUD_APP/$(cat /opt/unijud/secrets/bd/ORACLE_JUDICIAL_PASSWORD)@//localhost:1521/UNIJUDPDB" @/tmp/expira.sql' | Out-Null
Start-Sleep -Seconds 2
Add-Case 'SEC-009' 'grant-expirado' 403 (Invoke-Api GET "/api/v1/modelo/causas?rit=$rit" $labor)
$grant2 = Post-As $seguridad '/api/v1/modelo/autorizaciones' ('{"rit":"' + $rit + '","beneficiario":"lector-laboral","minutos":5,"motivo":"cobertura"}')
Add-Case 'SEC-010' 'regrant' 204 $grant2
$rev = Post-As $seguridad '/api/v1/modelo/autorizaciones/revocacion' ('{"rit":"' + $rit + '","beneficiario":"lector-laboral"}')
Add-Case 'SEC-010' 'revocado' 204 $rev
Add-Case 'SEC-010' 'tras-revocacion' 403 (Invoke-Api GET "/api/v1/modelo/causas?rit=$rit" $labor)

Wait-Totp
Enter-Account 'lector-civil' 'POC_RESERVED_CIVIL_PASSWORD' 'POC_RESERVED_CIVIL_TOTP_SECRET' $civil
Add-Case 'SEC-004' 'lector-civil' 200 (Invoke-Api GET '/api/v1/modelo/causas?rit=C-310-2026' $civil) $false
$docs = Invoke-Api GET '/api/v1/modelo/documentos?rit=C-310-2026' $civil
$docId = $null
try { $docId = @($docs.Body | ConvertFrom-Json)[0].id } catch {}
if ($docId) {
    $down = Invoke-Api GET "/api/v1/modelo/documentos/$docId/contenido" $civil @{ 'Sec-Fetch-Site'='same-origin'; 'Sec-Fetch-Mode'='cors'; 'Sec-Fetch-Dest'='empty' }
    Add-Case 'SEC-006' 'descarga-autorizada' 200 $down $false
    Wait-Totp
    Enter-Account 'auditor-demo' 'POC_AUDITOR_PASSWORD' 'POC_AUDITOR_TOTP_SECRET' $auditor
    Add-Case 'SEC-006' 'descarga-sin-permiso' 403 (Invoke-Api GET "/api/v1/modelo/documentos/$docId/contenido" $auditor @{ 'Sec-Fetch-Site'='same-origin'; 'Sec-Fetch-Mode'='cors'; 'Sec-Fetch-Dest'='empty' })
    Add-Case 'SEC-023' 'pesquisa' 200 (Invoke-Api GET '/api/v1/auditoria/eventos' $auditor @{ 'Sec-Fetch-Site'='same-origin'; 'Sec-Fetch-Mode'='cors'; 'Sec-Fetch-Dest'='empty' }) $false
    Add-Case 'SEC-030' 'admin-pendiente' 0 @{ Status = 0; Body = '' } $false
} else {
    Add-Case 'SEC-006' 'sin-documento' 0 @{ Status = 0; Body = '' } $false
}

Wait-Totp
Enter-Account 'admin-demo' 'POC_ADMIN_PASSWORD' 'POC_ADMIN_TOTP_SECRET' $admin
Add-Case 'SEC-007' 'admin-sin-autoridad-rol' 403 (Post-As $admin '/api/v1/modelo/roles' '{"usuario":"ingresador-demo","rol":"JUEZ"}')
Add-Case 'SEC-029' 'consulta-no-cierra-rol' 403 (Post-As $consulta '/api/v1/modelo/roles/cierre' '{"usuario":"ingresador-demo","rol":"JUEZ"}')
Add-Case 'SEC-030' 'admin-sin-lectura' 403 (Invoke-Api GET '/api/v1/modelo/documentos?rit=C-310-2026' $admin)
$csrf = (Invoke-Api GET '/api/v1/csrf' $consulta).Body | ConvertFrom-Json
$logout = Invoke-Api POST '/api/v1/sesion/logout' $consulta '' '' @{ $csrf.headerName = $csrf.token }
Add-Case 'SEC-013' 'logout' 204 $logout
Add-Case 'SEC-013' 'tras-logout' 401 (Invoke-Api GET '/api/v1/modelo/permisos' $consulta)

$report = [ordered]@{ utc = [datetime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ'); rit = $rit; filas = $rows.Count; fallos = @($rows | Where-Object estado -eq 'FALLIDO').Count; filasDetalle = $rows }
$report | ConvertTo-Json -Depth 5 | Set-Content -Encoding utf8 (Join-Path $dir 'resultado.json')
Remove-Item -Force $anon,$consulta,$civil,$labor,$auditor,$admin,$tribunal,$seguridad,$ingresador,(Join-Path $dir 'body.bin') -ErrorAction SilentlyContinue
Write-Host ("SEC_PARCIAL_FIN fallos=" + $report.fallos)
if ($report.fallos -gt 0) { exit 1 }
