#Requires -Version 7.4
$ErrorActionPreference = 'Stop'
$root = 'c:\Projects\CAPJ\PoC_Seguridad'
. (Join-Path $root 'scripts\totp-code.ps1')
$dir = $PSScriptRoot
$secrets = Join-Path $root '.poc\docker-secrets\sistema'
$cert = Join-Path $dir 'localhost.pem'
$rows = [System.Collections.Generic.List[object]]::new()
function Read-Secret([string]$Name) { ([IO.File]::ReadAllText((Join-Path $secrets $Name))).Trim() }
function Invoke-Api {
    param([string]$Method, [string]$Path, [string]$Jar, [string]$Body, [string]$ContentType, [hashtable]$Headers = @{})
    $curlArgs = @('--silent','--show-error','--cacert',$cert,'--cookie',$Jar,'--cookie-jar',$Jar,'-o','-','-w',"`n__STATUS__:%{http_code}",'-X',$Method,"https://127.0.0.1:8443$Path")
    foreach ($name in $Headers.Keys) { $curlArgs += @('-H', "${name}: $($Headers[$name])") }
    if ($Body) {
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
function Wait-Totp { Start-Sleep -Seconds (30 - ([DateTimeOffset]::UtcNow.ToUnixTimeSeconds() % 30) + 1) }
function Enter-Account([string]$User, [string]$PasswordFile, [string]$TotpFile, [string]$Jar) {
    if (Test-Path $Jar) { Remove-Item $Jar -Force }
    $csrf = (Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $Jar).Body | ConvertFrom-Json
    $otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret $TotpFile)
    $body = 'username=' + [uri]::EscapeDataString($User) + '&password=' + [uri]::EscapeDataString((Read-Secret $PasswordFile)) + '&otp=' + [uri]::EscapeDataString($otp)
    $login = Invoke-Api -Method POST -Path '/api/v1/sesion' -Jar $Jar -Body $body -ContentType 'application/x-www-form-urlencoded' -Headers @{ $csrf.headerName = $csrf.token }
    if ($login.Status -eq 401) {
        Wait-Totp
        if (Test-Path $Jar) { Remove-Item $Jar -Force }
        $csrf = (Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $Jar).Body | ConvertFrom-Json
        $otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret $TotpFile)
        $body = 'username=' + [uri]::EscapeDataString($User) + '&password=' + [uri]::EscapeDataString((Read-Secret $PasswordFile)) + '&otp=' + [uri]::EscapeDataString($otp)
        $login = Invoke-Api -Method POST -Path '/api/v1/sesion' -Jar $Jar -Body $body -ContentType 'application/x-www-form-urlencoded' -Headers @{ $csrf.headerName = $csrf.token }
    }
    if ($login.Status -ne 204) { throw "Login $User $($login.Status)" }
}
function Add-Case([string]$Sec, [string]$Caso, [int]$Esperado, $Resp, [bool]$EmptyOnDeny = $true) {
    $ok = $Resp.Status -eq $Esperado
    if ($ok -and $EmptyOnDeny -and $Esperado -in 401,403,429,503) { $ok = $Resp.Body.Length -eq 0 }
    $script:rows.Add([pscustomobject]@{ sec = $Sec; caso = $Caso; esperado = $Esperado; obtenido = $Resp.Status; bytes = $Resp.Body.Length; estado = $(if ($ok) {'VERIFICADO'} else {'FALLIDO'}) })
    Write-Host ("{0} {1} {2}->{3} bytes={4} {5}" -f $Sec, $Caso, $Esperado, $Resp.Status, $Resp.Body.Length, $(if ($ok) {'OK'} else {'FAIL'}))
}

$fetch = @{ 'Sec-Fetch-Site' = 'same-origin'; 'Sec-Fetch-Mode' = 'cors'; 'Sec-Fetch-Dest' = 'empty' }
$consulta = Join-Path $dir 'consulta.jar'
$auditor = Join-Path $dir 'auditor.jar'
$civil = Join-Path $dir 'civil.jar'
$rest = Get-Content (Join-Path $dir 'resultado-rest.json') -Raw | ConvertFrom-Json
$docId = $rest.docId

Enter-Account 'consulta-demo' 'POC_LOGIN_PASSWORD' 'POC_LOGIN_TOTP_SECRET' $consulta
Add-Case 'SEC-022' 'pesquisa-consulta-con-fetch' 403 (Invoke-Api -Method GET -Path '/api/v1/auditoria/eventos' -Jar $consulta -Headers $fetch)
Wait-Totp
Enter-Account 'auditor-demo' 'POC_AUDITOR_PASSWORD' 'POC_AUDITOR_TOTP_SECRET' $auditor
$pesquisa = Invoke-Api -Method GET -Path '/api/v1/auditoria/eventos?limite=5' -Jar $auditor -Headers $fetch
Add-Case 'SEC-023' 'pesquisa-auditor-con-fetch' 200 $pesquisa $false
$sinFetch = Invoke-Api -Method GET -Path '/api/v1/auditoria/eventos?limite=5' -Jar $auditor
Add-Case 'SEC-023' 'pesquisa-sin-fetch' 403 $sinFetch

Wait-Totp
Enter-Account 'lector-civil' 'POC_RESERVED_CIVIL_PASSWORD' 'POC_RESERVED_CIVIL_TOTP_SECRET' $civil
$down = Invoke-Api -Method GET -Path "/api/v1/modelo/documentos/$docId/contenido" -Jar $civil
$match = $false
$keys = ''
try {
    $json = $down.Body | ConvertFrom-Json
    $keys = (($json.PSObject.Properties.Name) -join ',')
    $plain = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($json.contenidoBase64))
    $match = $plain.StartsWith('SEC-REST-')
    $plain = $null
} catch {}
$ok = $down.Status -eq 200 -and $match
$rows.Add([pscustomobject]@{ sec = 'SEC-006'; caso = 'descarga-base64'; esperado = 200; obtenido = $down.Status; bytes = $down.Body.Length; estado = $(if ($ok) {'VERIFICADO'} else {'FALLIDO'}) })
Write-Host ("SEC-006 descarga-base64 200->{0} keys={1} match={2} {3}" -f $down.Status, $keys, $match, $(if ($ok) {'OK'} else {'FAIL'}))

$report = [ordered]@{ utc = [datetime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ'); pesquisaBytes = $pesquisa.Body.Length; filasDetalle = $rows; fallos = @($rows | Where-Object estado -eq 'FALLIDO').Count }
$report | ConvertTo-Json -Depth 5 | Set-Content -Encoding utf8 (Join-Path $dir 'resultado-audit.json')
Remove-Item -Force $consulta,$auditor,$civil,(Join-Path $dir 'body.bin') -ErrorAction SilentlyContinue
Write-Host ("AUDIT_FIN fallos=" + $report.fallos)
if ($report.fallos -gt 0) { exit 1 }
