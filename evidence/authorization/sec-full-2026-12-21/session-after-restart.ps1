#Requires -Version 7.4
$ErrorActionPreference = 'Stop'
$root = 'c:\Projects\CAPJ\PoC_Seguridad'
. (Join-Path $root 'scripts\totp-code.ps1')
$dir = $PSScriptRoot
$secrets = Join-Path $root '.poc\docker-secrets\sistema'
$pem = (docker --context desktop-linux exec unijud-app cat /tmp/unijud-tls/localhost.pem | Out-String).Trim()
$cert = Join-Path $dir 'localhost.pem'
[IO.File]::WriteAllText($cert, $pem + "`n")
$jar = Join-Path $dir 'restart.jar'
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
$stale = Invoke-Api -Method GET -Path '/api/v1/modelo/causas?rit=C-720235-2026' -Jar $jar
if (Test-Path $jar) { Remove-Item $jar -Force }
$csrf = (Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $jar).Body | ConvertFrom-Json
$otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret 'POC_RESERVED_LABOR_TOTP_SECRET')
$body = 'username=lector-laboral&password=' + [uri]::EscapeDataString((Read-Secret 'POC_RESERVED_LABOR_PASSWORD')) + '&otp=' + [uri]::EscapeDataString($otp)
$login = Invoke-Api -Method POST -Path '/api/v1/sesion' -Jar $jar -Body $body -ContentType 'application/x-www-form-urlencoded' -Headers @{ $csrf.headerName = $csrf.token }
if ($login.Status -eq 401) {
    Start-Sleep -Seconds (30 - ([DateTimeOffset]::UtcNow.ToUnixTimeSeconds() % 30) + 1)
    if (Test-Path $jar) { Remove-Item $jar -Force }
    $csrf = (Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $jar).Body | ConvertFrom-Json
    $otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret 'POC_RESERVED_LABOR_TOTP_SECRET')
    $body = 'username=lector-laboral&password=' + [uri]::EscapeDataString((Read-Secret 'POC_RESERVED_LABOR_PASSWORD')) + '&otp=' + [uri]::EscapeDataString($otp)
    $login = Invoke-Api -Method POST -Path '/api/v1/sesion' -Jar $jar -Body $body -ContentType 'application/x-www-form-urlencoded' -Headers @{ $csrf.headerName = $csrf.token }
}
$causa = Invoke-Api -Method GET -Path '/api/v1/modelo/causas?rit=C-720235-2026' -Jar $jar
$report = [ordered]@{ utc = [datetime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ'); staleSession = $stale.Status; staleBytes = $stale.Body.Length; login = $login.Status; grant = $causa.Status }
$report | ConvertTo-Json | Set-Content -Encoding utf8 (Join-Path $dir 'restart-after.json')
Remove-Item -Force $jar,(Join-Path $dir 'body.bin') -ErrorAction SilentlyContinue
Write-Host ("AFTER_RESTART stale=" + $stale.Status + " login=" + $login.Status + " grant=" + $causa.Status)
