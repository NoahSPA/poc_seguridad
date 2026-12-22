#Requires -Version 7.4
$ErrorActionPreference = 'Stop'
$root = 'c:\Projects\CAPJ\PoC_Seguridad'
. (Join-Path $root 'scripts\totp-code.ps1')
$dir = $PSScriptRoot
$secrets = Join-Path $root '.poc\docker-secrets\sistema'
$cert = Join-Path $dir 'localhost.pem'
$pem = (docker --context desktop-linux exec unijud-app cat /tmp/unijud-tls/localhost.pem | Out-String).Trim()
[IO.File]::WriteAllText($cert, $pem + "`n")
$rows = [System.Collections.Generic.List[object]]::new()
$notes = [ordered]@{}

function Read-Secret([string]$Name) { ([IO.File]::ReadAllText((Join-Path $secrets $Name))).Trim() }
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
    $otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret $TotpFile)
    $body = 'username=' + [uri]::EscapeDataString($User) + '&password=' + [uri]::EscapeDataString((Read-Secret $PasswordFile)) + '&otp=' + [uri]::EscapeDataString($otp)
    $login = Invoke-Api POST '/api/v1/sesion' $Jar $body 'application/x-www-form-urlencoded' @{ $csrf.headerName = $csrf.token }
    if ($login.Status -eq 401) {
        Wait-Totp
        if (Test-Path $Jar) { Remove-Item $Jar -Force }
        $csrf = (Invoke-Api GET '/api/v1/csrf' $Jar).Body | ConvertFrom-Json
        $otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret $TotpFile)
        $body = 'username=' + [uri]::EscapeDataString($User) + '&password=' + [uri]::EscapeDataString((Read-Secret $PasswordFile)) + '&otp=' + [uri]::EscapeDataString($otp)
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
    if ($ok -and $EmptyOnDeny -and $Esperado -in 401,403,429,503) { $ok = $Resp.Body.Length -eq 0 }
    $script:rows.Add([pscustomobject]@{ sec = $Sec; caso = $Caso; esperado = $Esperado; obtenido = $Resp.Status; bytes = $Resp.Body.Length; estado = $(if ($ok) {'VERIFICADO'} else {'FALLIDO'}) })
    Write-Host ("{0} {1} {2}->{3} bytes={4} {5}" -f $Sec, $Caso, $Esperado, $Resp.Status, $Resp.Body.Length, $(if ($ok) {'OK'} else {'FAIL'}))
}
function Add-Note([string]$Sec, [string]$Caso, [string]$Estado, [string]$Detalle) {
    $script:rows.Add([pscustomobject]@{ sec = $Sec; caso = $Caso; esperado = $Detalle; obtenido = $Detalle; bytes = 0; estado = $Estado })
    Write-Host ("{0} {1} {2} {3}" -f $Sec, $Caso, $Estado, $Detalle)
}

$fetch = @{ 'Sec-Fetch-Site' = 'same-origin'; 'Sec-Fetch-Mode' = 'cors'; 'Sec-Fetch-Dest' = 'empty' }
$consulta = Join-Path $dir 'consulta.jar'
$civil = Join-Path $dir 'civil.jar'
$labor = Join-Path $dir 'labor.jar'
$auditor = Join-Path $dir 'auditor.jar'
$admin = Join-Path $dir 'admin.jar'
$seguridad = Join-Path $dir 'seguridad.jar'
$ingresador = Join-Path $dir 'ingresador.jar'
$tribunal = Join-Path $dir 'tribunal.jar'
$tramitador = Join-Path $dir 'tramitador.jar'
$anon = Join-Path $dir 'anon.jar'
$rit = 'C-' + (Get-Random -Minimum 700000 -Maximum 799999) + '-2026'
$marca = 'SEC-REST-' + [guid]::NewGuid().ToString('N').Substring(0, 8)

Enter-Account 'consulta-demo' 'POC_LOGIN_PASSWORD' 'POC_LOGIN_TOTP_SECRET' $consulta
$reservada = Invoke-Api GET '/api/v1/modelo/causas?rit=C-310-2026' $consulta
Add-Case 'SEC-003' 'consulta-restringida' 403 $reservada
$notes.sec003 = @{ status = $reservada.Status; bytes = $reservada.Body.Length }

Wait-Totp
Enter-Account 'ingresador-demo' 'POC_INGRESADOR_PASSWORD' 'POC_INGRESADOR_TOTP_SECRET' $ingresador
$extra = Post-As $ingresador '/api/v1/modelo/causas' ('{"rit":"' + $rit + '","caratula":"sintetica","clasificacion":"PUBLICA","tribunal":"LABORAL-01"}')
Add-Case 'SEC-015' 'campo-extra-ingresador' 400 $extra $false
if ($extra.Status -eq 201) {
    $notes.sec015 = 'El DTO aceptó el alta e ignoró el campo extra.'
} elseif ($extra.Status -ne 400) {
    $altaLimpia = Post-As $ingresador '/api/v1/modelo/causas' ('{"rit":"' + $rit + '","caratula":"sintetica","clasificacion":"PUBLICA"}')
    Add-Case 'SEC-036' 'alta-para-resto' 201 $altaLimpia $false
} else {
    $altaLimpia = Post-As $ingresador '/api/v1/modelo/causas' ('{"rit":"' + $rit + '","caratula":"sintetica","clasificacion":"PUBLICA"}')
    Add-Case 'SEC-036' 'alta-para-resto' 201 $altaLimpia $false
}

Wait-Totp
Enter-Account 'admin-demo' 'POC_ADMIN_PASSWORD' 'POC_ADMIN_TOTP_SECRET' $admin
$cierreJuez = Post-As $admin '/api/v1/modelo/roles/cierre' '{"usuario":"ingresador-demo","rol":"JUEZ"}'
$notes.cierreJuez = $cierreJuez.Status
Add-Case 'SEC-007' 'consulta-asigna-rol' 403 (Post-As $consulta '/api/v1/modelo/roles' '{"usuario":"lector-civil","rol":"JUEZ"}')
Add-Case 'SEC-028' 'autenticado-no-catalogada' 403 (Invoke-Api GET '/api/v1/no-catalogada' $consulta)

Wait-Totp
Enter-Account 'auditor-demo' 'POC_AUDITOR_PASSWORD' 'POC_AUDITOR_TOTP_SECRET' $auditor
$pesquisa = Invoke-Api GET '/api/v1/auditoria/eventos?limite=5' $auditor $fetch
Add-Case 'SEC-023' 'pesquisa-auditor' 200 $pesquisa $false
$notes.sec023bytes = $pesquisa.Body.Length
$posesion = Post-As $auditor '/api/v1/posesion/desafio?rit=C-310-2026&operacion=RESERVADO' ''
Add-Case 'SEC-027' 'desafio-autenticado' 404 $posesion $false
$notes.sec027 = $posesion.Status

Wait-Totp
Enter-Account 'lector-civil' 'POC_RESERVED_CIVIL_PASSWORD' 'POC_RESERVED_CIVIL_TOTP_SECRET' $civil
$altaDoc = Post-As $civil '/api/v1/modelo/documentos' ('{"rit":"C-310-2026","nombre":"nota-sec","contenido":"' + $marca + '"}')
Add-Case 'SEC-006' 'alta-documento-vivo' 201 $altaDoc $false
$docId = $null
try { $docId = ($altaDoc.Body | ConvertFrom-Json).id } catch {}
$notes.docId = $docId
if ($docId) {
    $down = Invoke-Api GET "/api/v1/modelo/documentos/$docId/contenido" $civil
    $match = $false
    try { $match = (($down.Body | ConvertFrom-Json).contenido | ForEach-Object { [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($_)) }) -eq $marca } catch {}
    $okDown = $down.Status -eq 200 -and $match
    $rows.Add([pscustomobject]@{ sec = 'SEC-006'; caso = 'descarga-documento-vivo'; esperado = 200; obtenido = $down.Status; bytes = $down.Body.Length; estado = $(if ($okDown) {'VERIFICADO'} else {'FALLIDO'}) })
    Write-Host ("SEC-006 descarga-documento-vivo 200->{0} match={1} {2}" -f $down.Status, $match, $(if ($okDown) {'OK'} else {'FAIL'}))
    Add-Case 'SEC-006' 'consulta-sin-descarga' 403 (Invoke-Api GET "/api/v1/modelo/documentos/$docId/contenido" $consulta)
    Add-Case 'SEC-030' 'admin-sin-descarga' 403 (Invoke-Api GET "/api/v1/modelo/documentos/$docId/contenido" $admin)
} 

Wait-Totp
Enter-Account 'tribunal-demo' 'POC_TRIBUNAL_PASSWORD' 'POC_TRIBUNAL_TOTP_SECRET' $tribunal
if ($extra.Status -ne 201) {
    $reserva = Post-As $tribunal '/api/v1/modelo/reservas' ('{"rit":"' + $rit + '"}')
    Add-Case 'SEC-037' 'reserva-resto' 200 $reserva $false
}
Wait-Totp
Enter-Account 'lector-laboral' 'POC_RESERVED_LABOR_PASSWORD' 'POC_RESERVED_LABOR_TOTP_SECRET' $labor
Wait-Totp
Enter-Account 'seguridad-demo' 'POC_SEGURIDAD_PASSWORD' 'POC_SEGURIDAD_TOTP_SECRET' $seguridad
$grant1 = Post-As $seguridad '/api/v1/modelo/autorizaciones' ('{"rit":"' + $rit + '","beneficiario":"lector-laboral","minutos":1,"motivo":"expira"}')
Add-Case 'SEC-009' 'grant-un-minuto' 204 $grant1
Add-Case 'SEC-009' 'antes-de-expirar' 200 (Invoke-Api GET "/api/v1/modelo/causas?rit=$rit" $labor) $false
Start-Sleep -Seconds 65
Add-Case 'SEC-009' 'despues-de-expirar' 403 (Invoke-Api GET "/api/v1/modelo/causas?rit=$rit" $labor)

$grant2 = Post-As $seguridad '/api/v1/modelo/autorizaciones' ('{"rit":"' + $rit + '","beneficiario":"lector-laboral","minutos":10,"motivo":"concurrente"}')
Add-Case 'SEC-031' 'grant-concurrente' 204 $grant2
Copy-Item (Join-Path $dir 'seguridad.jar') (Join-Path $dir 'seguridad-a.jar') -Force
Copy-Item (Join-Path $dir 'seguridad.jar') (Join-Path $dir 'seguridad-b.jar') -Force
$jobs = @('a','b') | ForEach-Object {
    $slot = $_
    Start-Job -ScriptBlock {
        param($Root, $Dir, $Cert, $Slot)
        $jar = Join-Path $Dir ("seguridad-" + $Slot + ".jar")
        $csrfRaw = & curl.exe --silent --cacert $Cert --cookie $jar --cookie-jar $jar 'https://127.0.0.1:8443/api/v1/csrf'
        $csrf = $csrfRaw | ConvertFrom-Json
        $bodyFile = Join-Path $Dir ("revoca-" + [guid]::NewGuid().ToString('N') + '.bin')
        [IO.File]::WriteAllText($bodyFile, '{"rit":"' + $using:rit + '","beneficiario":"lector-laboral"}')
        $raw = & curl.exe --silent --cacert $Cert --cookie $jar --cookie-jar $jar -o - -w "`n__STATUS__:%{http_code}" -X POST 'https://127.0.0.1:8443/api/v1/modelo/autorizaciones/revocacion' -H "$($csrf.headerName): $($csrf.token)" -H 'Content-Type: application/json' --data-binary "@$bodyFile"
        Remove-Item $bodyFile -Force -ErrorAction SilentlyContinue
        $text = ($raw | Out-String)
        $mark = $text.LastIndexOf('__STATUS__:')
        [int]$text.Substring($mark + 11).Trim()
    } -ArgumentList $root, $dir, $cert, $slot
}
$revStatuses = @($jobs | Wait-Job | Receive-Job)
$jobs | Remove-Job
$notes.sec031 = $revStatuses
$despues = Invoke-Api GET "/api/v1/modelo/causas?rit=$rit" $labor
Add-Case 'SEC-031' 'tras-revocacion-concurrente' 403 $despues
$revOk = ($revStatuses | Where-Object { $_ -eq 204 }).Count -ge 1 -and $despues.Status -eq 403
$rows.Add([pscustomobject]@{ sec = 'SEC-031'; caso = 'estados-revocacion'; esperado = 'al-menos-un-204'; obtenido = ($revStatuses -join ','); bytes = 0; estado = $(if ($revOk) {'VERIFICADO'} else {'FALLIDO'}) })
Write-Host ("SEC-031 estados=" + ($revStatuses -join ',') + " " + $(if ($revOk) {'OK'} else {'FAIL'}))

Wait-Totp
Enter-Account 'tramitador-demo' 'POC_TRAMITADOR_PASSWORD' 'POC_TRAMITADOR_TOTP_SECRET' $tramitador
$antesRol = Invoke-Api GET '/api/v1/modelo/causas?rit=C-310-2026' $tramitador
$cierre = Post-As $admin '/api/v1/modelo/roles/cierre' '{"usuario":"tramitador-demo","rol":"TRAMITADOR"}'
$despuesRol = Invoke-Api GET '/api/v1/modelo/causas?rit=C-310-2026' $tramitador
$restaura = Post-As $admin '/api/v1/modelo/roles' '{"usuario":"tramitador-demo","rol":"TRAMITADOR"}'
$notes.sec029 = @{ antes = $antesRol.Status; cierre = $cierre.Status; despues = $despuesRol.Status; restaura = $restaura.Status }
$ok029 = $antesRol.Status -eq 200 -and $cierre.Status -eq 204 -and $despuesRol.Status -in 401,403 -and $restaura.Status -eq 204
$rows.Add([pscustomobject]@{ sec = 'SEC-029'; caso = 'cierre-rol-sesion-activa'; esperado = 'reevaluacion'; obtenido = "$($antesRol.Status)/$($cierre.Status)/$($despuesRol.Status)/$($restaura.Status)"; bytes = $despuesRol.Body.Length; estado = $(if ($ok029) {'VERIFICADO'} else {'FALLIDO'}) })
Write-Host ("SEC-029 {0}/{1}/{2}/{3} {4}" -f $antesRol.Status, $cierre.Status, $despuesRol.Status, $restaura.Status, $(if ($ok029) {'OK'} else {'FAIL'}))

$grantKeep = Post-As $seguridad '/api/v1/modelo/autorizaciones' ('{"rit":"' + $rit + '","beneficiario":"lector-laboral","minutos":30,"motivo":"reinicio"}')
Add-Case 'SEC-034' 'grant-antes-reinicio' 204 $grantKeep
$notes.rit = $rit
$notes.laborAntesReinicio = (Invoke-Api GET "/api/v1/modelo/causas?rit=$rit" $labor).Status

$report = [ordered]@{ utc = [datetime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ'); rit = $rit; docId = $docId; marcaPresente = [bool]$docId; notas = $notes; filas = $rows.Count; fallos = @($rows | Where-Object estado -eq 'FALLIDO').Count; filasDetalle = $rows }
$report | ConvertTo-Json -Depth 6 | Set-Content -Encoding utf8 (Join-Path $dir 'resultado-rest.json')
Remove-Item -Force $consulta,$civil,$labor,$auditor,$admin,$seguridad,$ingresador,$tribunal,$tramitador,$anon,(Join-Path $dir 'body.bin'),(Join-Path $dir 'seguridad-a.jar'),(Join-Path $dir 'seguridad-b.jar') -ErrorAction SilentlyContinue
Write-Host ("SEC_REST_FIN fallos=" + $report.fallos + " rit=" + $rit + " doc=" + $docId)
if ($report.fallos -gt 0) { exit 1 }
