#Requires -Version 7.4
$ErrorActionPreference = 'Stop'
$root = 'c:\Projects\CAPJ\PoC_Seguridad'
. (Join-Path $root 'scripts\totp-code.ps1')
$dir = $PSScriptRoot
$secrets = Join-Path $root '.poc\docker-secrets\sistema'
$pem = (docker --context desktop-linux exec unijud-app cat /tmp/unijud-tls/localhost.pem | Out-String).Trim()
$cert = Join-Path $dir 'localhost.pem'
[IO.File]::WriteAllText($cert, $pem + "`n")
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
$civil = Join-Path $dir 'pending-civil.jar'
$doc = 'b35274ea-eb6d-4b53-93ce-96e1b13d7548'
Wait-Totp
Enter-Account 'lector-civil' 'POC_RESERVED_CIVIL_PASSWORD' 'POC_RESERVED_CIVIL_TOTP_SECRET' $civil
docker --context desktop-linux exec unijud-app touch /tmp/unijud-tls/kek-unavailable | Out-Null
$downOff = Invoke-Api -Method GET -Path "/api/v1/modelo/documentos/$doc/contenido" -Jar $civil
docker --context desktop-linux exec unijud-app rm -f /tmp/unijud-tls/kek-unavailable | Out-Null
$downOn = Invoke-Api -Method GET -Path "/api/v1/modelo/documentos/$doc/contenido" -Jar $civil
Write-Host ("SEC-019 off=" + $downOff.Status + " bytes=" + $downOff.Body.Length + " on=" + $downOn.Status)
$before = Invoke-Api -Method GET -Path '/api/v1/modelo/causas?rit=C-310-2026' -Jar $civil
docker --context desktop-linux exec unijud-app touch /tmp/unijud-tls/permissions-down | Out-Null
$denied = Invoke-Api -Method GET -Path '/api/v1/modelo/causas?rit=C-310-2026' -Jar $civil
docker --context desktop-linux exec unijud-app rm -f /tmp/unijud-tls/permissions-down | Out-Null
$after = Invoke-Api -Method GET -Path '/api/v1/modelo/causas?rit=C-310-2026' -Jar $civil
Write-Host ("SEC-035 before=" + $before.Status + " down=" + $denied.Status + " bytes=" + $denied.Body.Length + " after=" + $after.Status)
Remove-Item -Force $civil,(Join-Path $dir 'body.bin') -ErrorAction SilentlyContinue
@{ sec019 = @($downOff.Status, $downOff.Body.Length, $downOn.Status); sec035 = @($before.Status, $denied.Status, $denied.Body.Length, $after.Status) } | ConvertTo-Json | Set-Content (Join-Path $dir 'resultado-pending.json')
