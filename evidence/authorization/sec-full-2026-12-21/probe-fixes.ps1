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
$consulta = Join-Path $dir 'fix-consulta.jar'
$civil = Join-Path $dir 'fix-civil.jar'
$ingresador = Join-Path $dir 'fix-ingresa.jar'
Enter-Account 'consulta-demo' 'POC_LOGIN_PASSWORD' 'POC_LOGIN_TOTP_SECRET' $consulta
$restringida = Invoke-Api -Method GET -Path '/api/v1/modelo/causas?rit=C-310-2026' -Jar $consulta
$publica = Invoke-Api -Method GET -Path '/api/v1/modelo/causas?rit=C-102770-2026' -Jar $consulta
Write-Host ("SEC-003 restringida=" + $restringida.Status + " bytes=" + $restringida.Body.Length)
Write-Host ("SEC-002 publica=" + $publica.Status + " bytes=" + $publica.Body.Length)
Wait-Totp
Enter-Account 'lector-civil' 'POC_RESERVED_CIVIL_PASSWORD' 'POC_RESERVED_CIVIL_TOTP_SECRET' $civil
$juez = Invoke-Api -Method GET -Path '/api/v1/modelo/causas?rit=C-310-2026' -Jar $civil
Write-Host ("SEC-004 juez=" + $juez.Status + " bytes=" + $juez.Body.Length)
Wait-Totp
Enter-Account 'ingresador-demo' 'POC_INGRESADOR_PASSWORD' 'POC_INGRESADOR_TOTP_SECRET' $ingresador
$rit = 'C-' + (Get-Random -Minimum 600000 -Maximum 699999) + '-2026'
$extra = Post-As $ingresador '/api/v1/modelo/causas' ('{"rit":"' + $rit + '","caratula":"sintetica","clasificacion":"PUBLICA","tribunal":"LABORAL-01"}')
Write-Host ("SEC-015 extra=" + $extra.Status + " bytes=" + $extra.Body.Length)
$limpia = Post-As $ingresador '/api/v1/modelo/causas' ('{"rit":"' + $rit + '","caratula":"sintetica","clasificacion":"PUBLICA"}')
Write-Host ("SEC-036 limpia=" + $limpia.Status + " bytes=" + $limpia.Body.Length)
Remove-Item -Force $consulta,$civil,$ingresador,(Join-Path $dir 'body.bin') -ErrorAction SilentlyContinue
@{ utc = [datetime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ'); sec003 = $restringida.Status; sec003bytes = $restringida.Body.Length; publica = $publica.Status; sec004 = $juez.Status; sec015 = $extra.Status; sec036 = $limpia.Status } | ConvertTo-Json | Set-Content (Join-Path $dir 'resultado-fixes.json')
