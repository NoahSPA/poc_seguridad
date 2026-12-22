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
$pub = Join-Path $env:TEMP 'unijud-pos-pub.txt'
$priv = Join-Path $env:TEMP 'unijud-pos-priv.pem'
$proofFile = Join-Path $env:TEMP 'unijud-pos-proof.txt'
$msgFile = Join-Path $env:TEMP 'unijud-pos-msg.txt'
$pubLen = node (Join-Path $dir 'possession-key.mjs') $pub $priv
$env:POC_POSSESSION_LECTOR_CIVIL = [IO.File]::ReadAllText($pub).Trim()
$env:ORACLE_19C_IMAGE = 'container-registry.oracle.com/database/enterprise:19.3.0.0'
& (Join-Path $root 'stop.ps1') -Mode Docker -Component Backend
& (Join-Path $root 'start.ps1') -Mode Docker -Component Backend -SkipBuild
$pem = (docker --context desktop-linux exec unijud-app cat /tmp/unijud-tls/localhost.pem | Out-String).Trim()
[IO.File]::WriteAllText($cert, $pem + "`n")
$civil = Join-Path $dir 'pending-civil.jar'
Wait-Totp
Enter-Account 'lector-civil' 'POC_RESERVED_CIVIL_PASSWORD' 'POC_RESERVED_CIVIL_TOTP_SECRET' $civil
$csrf = (Invoke-Api -Method GET -Path '/api/v1/csrf' -Jar $civil).Body | ConvertFrom-Json
$challenge = Invoke-Api -Method POST -Path '/api/v1/posesion/desafio?operacion=RESERVADO&rit=C-310-2026' -Jar $civil -Body '' -ContentType 'application/x-www-form-urlencoded' -Headers @{ $csrf.headerName = $csrf.token }
$parsed = $challenge.Body | ConvertFrom-Json
[IO.File]::WriteAllText($msgFile, $parsed.mensaje)
$proofLen = node (Join-Path $dir 'possession-sign.mjs') $priv $msgFile $proofFile
$proof = [IO.File]::ReadAllText($proofFile).Trim()
$doc = 'b35274ea-eb6d-4b53-93ce-96e1b13d7548'
$missing = Invoke-Api -Method GET -Path "/api/v1/modelo/documentos/$doc/contenido" -Jar $civil
$ok = Invoke-Api -Method GET -Path "/api/v1/modelo/documentos/$doc/contenido" -Jar $civil -Headers @{ 'X-Device-Proof' = $proof }
$reuse = Invoke-Api -Method GET -Path "/api/v1/modelo/documentos/$doc/contenido" -Jar $civil -Headers @{ 'X-Device-Proof' = $proof }
Write-Host ("SEC-027 pubLen=$pubLen proofLen=$proofLen challenge=$($challenge.Status) missing=$($missing.Status) ok=$($ok.Status) reuse=$($reuse.Status)")
Remove-Item -Force $civil,$pub,$priv,$proofFile,$msgFile,(Join-Path $dir 'body.bin') -ErrorAction SilentlyContinue
Remove-Item Env:POC_POSSESSION_LECTOR_CIVIL
& (Join-Path $root 'stop.ps1') -Mode Docker -Component Backend
& (Join-Path $root 'start.ps1') -Mode Docker -Component Backend -SkipBuild
Write-Host 'SEC-027 restored'
@{ challenge = $challenge.Status; missing = $missing.Status; ok = $ok.Status; reuse = $reuse.Status; pubLen = [int]$pubLen; proofLen = [int]$proofLen } | ConvertTo-Json | Set-Content (Join-Path $dir 'resultado-possession.json')
