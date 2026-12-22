#Requires -Version 7.4
$ErrorActionPreference = 'Stop'
$root = 'c:\Projects\CAPJ\PoC_Seguridad'
. (Join-Path $root 'scripts\totp-code.ps1')
$dir = $PSScriptRoot
$secrets = Join-Path $root '.poc\docker-secrets\sistema'
$cert = Join-Path $dir 'localhost.pem'
$jar = Join-Path $dir 'rate.jar'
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
Write-Host 'RATE_WAIT_WINDOW'
Start-Sleep -Seconds 61
$statuses = @()
for ($i = 1; $i -le 21; $i++) {
    if (Test-Path $jar) { Remove-Item $jar -Force }
    $csrf = (Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $jar).Body | ConvertFrom-Json
    $body = 'username=consulta-demo&password=clave-incorrecta&otp=000000'
    $login = Invoke-Api -Method POST -Path '/api/v1/sesion' -Jar $jar -Body $body -ContentType 'application/x-www-form-urlencoded' -Headers @{ $csrf.headerName = $csrf.token }
    $statuses += $login.Status
    Write-Host ("LOGIN_FAIL_$i status=" + $login.Status + " bytes=" + $login.Body.Length)
}
$got429 = $statuses[-1] -eq 429
Write-Host 'RATE_WAIT_RECOVERY'
Start-Sleep -Seconds 61
if (Test-Path $jar) { Remove-Item $jar -Force }
$csrf = (Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $jar).Body | ConvertFrom-Json
$otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret 'POC_LOGIN_TOTP_SECRET')
$body = 'username=consulta-demo&password=' + [uri]::EscapeDataString((Read-Secret 'POC_LOGIN_PASSWORD')) + '&otp=' + [uri]::EscapeDataString($otp)
$okLogin = Invoke-Api -Method POST -Path '/api/v1/sesion' -Jar $jar -Body $body -ContentType 'application/x-www-form-urlencoded' -Headers @{ $csrf.headerName = $csrf.token }
if ($okLogin.Status -eq 401) {
    Start-Sleep -Seconds (30 - ([DateTimeOffset]::UtcNow.ToUnixTimeSeconds() % 30) + 1)
    if (Test-Path $jar) { Remove-Item $jar -Force }
    $csrf = (Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $jar).Body | ConvertFrom-Json
    $otp = Get-UnijudTotpCode -EncodedSecret (Read-Secret 'POC_LOGIN_TOTP_SECRET')
    $body = 'username=consulta-demo&password=' + [uri]::EscapeDataString((Read-Secret 'POC_LOGIN_PASSWORD')) + '&otp=' + [uri]::EscapeDataString($otp)
    $okLogin = Invoke-Api -Method POST -Path '/api/v1/sesion' -Jar $jar -Body $body -ContentType 'application/x-www-form-urlencoded' -Headers @{ $csrf.headerName = $csrf.token }
}
$report = [ordered]@{
    utc = [datetime]::UtcNow.ToString('yyyy-MM-ddTHH:mm:ssZ')
    statuses = $statuses
    last = $statuses[-1]
    recovered = $okLogin.Status
    estado = $(if ($got429 -and $okLogin.Status -eq 204) { 'VERIFICADO' } else { 'FALLIDO' })
}
$report | ConvertTo-Json | Set-Content -Encoding utf8 (Join-Path $dir 'resultado-rate.json')
Remove-Item -Force $jar,(Join-Path $dir 'body.bin') -ErrorAction SilentlyContinue
Write-Host ("RATE_FIN last=" + $statuses[-1] + " recovered=" + $okLogin.Status + " " + $report.estado)
if ($report.estado -ne 'VERIFICADO') { exit 1 }
