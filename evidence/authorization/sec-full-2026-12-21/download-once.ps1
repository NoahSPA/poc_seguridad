#Requires -Version 7.4
param([string]$DocId, [string]$OutJson)
$ErrorActionPreference = 'Stop'
$root = 'c:\Projects\CAPJ\PoC_Seguridad'
. (Join-Path $root 'scripts\totp-code.ps1')
$dir = $PSScriptRoot
$secrets = Join-Path $root '.poc\docker-secrets\sistema'
$cert = Join-Path $dir 'localhost.pem'
$pem = (docker --context desktop-linux exec unijud-app cat /tmp/unijud-tls/localhost.pem | Out-String).Trim()
[IO.File]::WriteAllText($cert, $pem + "`n")
$jar = Join-Path $dir 'civil-dl.jar'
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
if (Test-Path $jar) { Remove-Item $jar -Force }
$csrf = (Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $jar).Body | ConvertFrom-Json
$otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret 'POC_RESERVED_CIVIL_TOTP_SECRET')
$body = 'username=lector-civil&password=' + [uri]::EscapeDataString((Read-Secret 'POC_RESERVED_CIVIL_PASSWORD')) + '&otp=' + [uri]::EscapeDataString($otp)
$login = Invoke-Api -Method POST -Path '/api/v1/sesion' -Jar $jar -Body $body -ContentType 'application/x-www-form-urlencoded' -Headers @{ $csrf.headerName = $csrf.token }
if ($login.Status -eq 401) {
    Start-Sleep -Seconds (30 - ([DateTimeOffset]::UtcNow.ToUnixTimeSeconds() % 30) + 1)
    if (Test-Path $jar) { Remove-Item $jar -Force }
    $csrf = (Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $jar).Body | ConvertFrom-Json
    $otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret 'POC_RESERVED_CIVIL_TOTP_SECRET')
    $body = 'username=lector-civil&password=' + [uri]::EscapeDataString((Read-Secret 'POC_RESERVED_CIVIL_PASSWORD')) + '&otp=' + [uri]::EscapeDataString($otp)
    $login = Invoke-Api -Method POST -Path '/api/v1/sesion' -Jar $jar -Body $body -ContentType 'application/x-www-form-urlencoded' -Headers @{ $csrf.headerName = $csrf.token }
}
if ($login.Status -ne 204) { throw "Login $($login.Status)" }
$down = Invoke-Api -Method GET -Path "/api/v1/modelo/documentos/$DocId/contenido" -Jar $jar
$match = $false
if ($down.Status -eq 200) {
    try {
        $plain = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String((($down.Body | ConvertFrom-Json).contenidoBase64)))
        $match = $plain.StartsWith('SEC-REST-')
        $plain = $null
    } catch {}
}
$result = [ordered]@{ utc = [datetime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ'); status = $down.Status; bytes = $down.Body.Length; match = $match }
$result | ConvertTo-Json | Set-Content -Encoding utf8 $OutJson
Remove-Item -Force $jar,(Join-Path $dir 'body.bin') -ErrorAction SilentlyContinue
Write-Host ("DOWNLOAD status=" + $down.Status + " bytes=" + $down.Body.Length + " match=" + $match)
