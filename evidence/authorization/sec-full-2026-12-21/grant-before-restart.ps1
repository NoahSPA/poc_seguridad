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
function Post-As([string]$Jar, [string]$Path, [string]$Body) {
    $csrf = (Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $Jar).Body | ConvertFrom-Json
    Invoke-Api -Method POST -Path $Path -Jar $Jar -Body $Body -ContentType 'application/json' -Headers @{ $csrf.headerName = $csrf.token }
}
$seguridad = Join-Path $dir 'seg-keep.jar'
$labor = Join-Path $dir 'restart.jar'
Wait-Totp
Enter-Account 'seguridad-demo' 'POC_SEGURIDAD_PASSWORD' 'POC_SEGURIDAD_TOTP_SECRET' $seguridad
$grant = Post-As $seguridad '/api/v1/modelo/autorizaciones' '{"rit":"C-720235-2026","beneficiario":"lector-laboral","minutos":30,"motivo":"persistencia"}'
Wait-Totp
Enter-Account 'lector-laboral' 'POC_RESERVED_LABOR_PASSWORD' 'POC_RESERVED_LABOR_TOTP_SECRET' $labor
$causa = Invoke-Api -Method GET -Path '/api/v1/modelo/causas?rit=C-720235-2026' -Jar $labor
Write-Host ("GRANT=" + $grant.Status + " ANTES=" + $causa.Status + " bytes=" + $causa.Body.Length)
Remove-Item -Force $seguridad,(Join-Path $dir 'body.bin') -ErrorAction SilentlyContinue
@{ grant = $grant.Status; antes = $causa.Status } | ConvertTo-Json | Set-Content (Join-Path $dir 'grant-before.json')
